package app.fiche.data

import app.fiche.apkg.ApkgPackage
import app.fiche.apkg.ApkgParser
import app.fiche.apkg.Card
import app.fiche.apkg.NoteTypeKind
import app.fiche.render.FieldMapping
import app.fiche.srs.CardState
import app.fiche.srs.FsrsScheduler
import app.fiche.srs.SrsCard
import java.io.File
import kotlin.math.max
import kotlin.math.min

/**
 * Opens an `.apkg` file into an [ImportSession]: first [ImportSession.preview] shows the note
 * types with guessed field mappings, then [ImportSession.commit] writes the chosen mappings to
 * the database and extracts media. All blocking work — call from an IO dispatcher.
 */
class PackageImporter(
    private val store: FicheStore,
    private val workRoot: File,
    val mediaDir: File,
) {
    init {
        mediaDir.mkdirs()
    }

    fun open(apkgFile: File, displayName: String): ImportSession =
        ImportSession(store, workRoot, mediaDir, apkgFile, displayName)
}

class ImportSession internal constructor(
    private val store: FicheStore,
    workRoot: File,
    private val mediaDir: File,
    private val apkgFile: File,
    val displayName: String,
) : AutoCloseable {

    private val workDir: File = File(workRoot, "import-${System.nanoTime()}").apply { mkdirs() }
    private val pkg: ApkgPackage = ApkgParser(AndroidSqlDriver()).parse(apkgFile, workDir)

    /** Top-level package names that hold notes of each note type (derived from decks/cards). */
    private fun packagesByType(): Map<Long, Set<String>> {
        val deckNames = pkg.decks.associate { it.id to it.name }
        val typeByNote = pkg.notes.associate { it.id to it.noteTypeId }
        val out = HashMap<Long, MutableSet<String>>()
        for (card in pkg.cards) {
            val typeId = typeByNote[card.noteId] ?: continue
            val deckName = deckNames[card.deckId] ?: continue
            out.getOrPut(typeId) { HashSet() }.add(deckName.substringBefore("::"))
        }
        return out
    }

    /** A previously saved mapping for the same note type (same raw fields), if this package has one. */
    private fun existingMapping(pkgName: String?, typeName: String, fields: List<String>): FieldMapping? {
        if (pkgName == null) return null
        return store.noteType(pkgName, typeName)?.takeIf { it.fields == fields }?.mapping
    }

    /** Parsed summary + guessed mappings; nothing has been written to the database yet. */
    fun preview(): ImportPreview {
        val samplesByType = HashMap<Long, List<String>>()
        val countsByType = HashMap<Long, Int>()
        for (note in pkg.notes) {
            countsByType[note.noteTypeId] = (countsByType[note.noteTypeId] ?: 0) + 1
            if (note.noteTypeId !in samplesByType) samplesByType[note.noteTypeId] = note.fields
        }
        val packages = packagesByType()
        val types = pkg.noteTypes.map { nt ->
            val isCloze = nt.kind == NoteTypeKind.CLOZE
            // Re-importing the same .apkg keeps the user's tuned mapping (custom names, deleted
            // fields, layout) as long as the raw field list is unchanged.
            val saved = packages[nt.id].orEmpty()
                .sorted()
                .firstNotNullOfOrNull { existingMapping(it, nt.name, nt.fields) }
            NoteTypePreview(
                id = nt.id,
                name = nt.name,
                isCloze = isCloze,
                fields = nt.fields,
                mapping = saved ?: FieldMapping.guess(nt.name, isCloze, nt.fields),
                noteCount = countsByType[nt.id] ?: 0,
                sampleFields = samplesByType[nt.id] ?: emptyList(),
                reusedMapping = saved != null,
            )
        }
        return ImportPreview(
            fileName = displayName,
            metaVersion = pkg.metaVersion,
            schemaVersion = pkg.schemaVersion,
            noteTypes = types,
            deckNames = pkg.decks.map { it.name },
            noteCount = pkg.notes.size,
            cardCount = pkg.cards.size,
            mediaCount = pkg.media.size,
            mediaBytes = pkg.media.sumOf { it.size },
        )
    }

    /**
     * Writes notes, cards, decks and media. Re-importing the same notes (same guid) updates their
     * content while keeping existing card schedules.
     */
    fun commit(mappings: Map<Long, FieldMapping>): ImportResult {
        val now = System.currentTimeMillis()
        val cardsByNote = pkg.cards.groupBy { it.noteId }
        val deckIdByPkgId = HashMap<Long, Long>()
        val deckNameByPkgId = pkg.decks.associate { it.id to it.name }
        val packagesByType = HashMap<Long, MutableSet<String>>()
        val packagesHint = packagesByType()
        val mappingByType = HashMap<Long, FieldMapping>()
        val seenTypes = HashSet<Long>()
        val decksTouched = HashSet<Long>()
        var notesAdded = 0
        var notesUpdated = 0
        var cardsAdded = 0
        var cardsSkipped = 0

        fun mappingFor(typeId: Long): FieldMapping? {
            mappingByType[typeId]?.let { return it }
            val noteType = pkg.noteTypes.firstOrNull { it.id == typeId } ?: return null
            val isCloze = noteType.kind == NoteTypeKind.CLOZE
            val resolved = mappings[typeId]
                ?: packagesHint[typeId].orEmpty().sorted()
                    .firstNotNullOfOrNull { existingMapping(it, noteType.name, noteType.fields) }
                ?: FieldMapping.guess(noteType.name, isCloze, noteType.fields)
            mappingByType[typeId] = resolved
            return resolved
        }

        store.beginImport()
        var committed = false
        try {
            for (deck in pkg.decks.sortedBy { it.name }) {
                deckIdByPkgId[deck.id] = store.findOrCreateDeck(deck.name, now)
            }
            var defaultDeckId: Long? = null

            for (note in pkg.notes) {
                val cards = cardsByNote[note.id].orEmpty()
                if (cards.isEmpty()) continue
                val noteType = pkg.noteTypes.firstOrNull { it.id == note.noteTypeId } ?: continue
                val mapping = mappingFor(noteType.id) ?: continue
                val content = mapping.toContent(note.fields)
                val tags = note.tags.joinToString(" ")
                seenTypes.add(noteType.id)

                val existingId = store.findNoteIdByGuid(note.guid)
                val noteId = if (existingId != null) {
                    store.updateNote(existingId, noteType.name, mapping.layout, content, tags, note.fields)
                    notesUpdated++
                    existingId
                } else {
                    val newId = store.insertNote(note.guid, noteType.name, mapping.layout, content, tags, now, note.fields)
                    notesAdded++
                    newId
                }

                for (card in cards) {
                    val deckId: Long = deckIdByPkgId[card.deckId]
                        ?: defaultDeckId
                        ?: store.findOrCreateDeck("Default", now).also { defaultDeckId = it }
                    val deckName = deckNameByPkgId[card.deckId] ?: "Default"
                    packagesByType.getOrPut(noteType.id) { HashSet() }.add(deckName.substringBefore("::"))
                    val created = store.insertCardIfAbsent(
                        noteId = noteId,
                        deckId = deckId,
                        ord = card.ord,
                        srs = srsFromAnki(card, now),
                        suspended = card.queue < 0,
                        now = now,
                    )
                    if (created) {
                        cardsAdded++
                        decksTouched.add(deckId)
                    } else {
                        cardsSkipped++
                    }
                }
            }
            // Remember each note type's original fields and the mapping applied, so package
            // settings can adjust the mapping later without re-importing.
            for (noteType in pkg.noteTypes) {
                if (noteType.id !in seenTypes) continue
                val isCloze = noteType.kind == NoteTypeKind.CLOZE
                val mapping = mappingFor(noteType.id) ?: FieldMapping.guess(noteType.name, isCloze, noteType.fields)
                val packages = packagesByType[noteType.id].orEmpty().ifEmpty { setOf("Default") }
                for (packageName in packages) {
                    store.upsertNoteType(packageName, noteType.name, isCloze, noteType.fields, mapping)
                }
            }
            store.finishImport(true)
            committed = true
        } finally {
            if (!committed) store.finishImport(false)
        }

        // Media is extracted after the database commit; a failure here leaves DB rows intact and
        // is reported to the caller as an import error.
        val mediaWritten = pkg.extractMedia(mediaDir)
        return ImportResult(
            notesAdded = notesAdded,
            notesUpdated = notesUpdated,
            cardsAdded = cardsAdded,
            cardsSkipped = cardsSkipped,
            mediaWritten = mediaWritten,
            decksTouched = decksTouched.size,
            noteTypes = pkg.noteTypes.size,
        )
    }

    override fun close() {
        runCatching { pkg.close() }
        workDir.deleteRecursively()
    }

    private fun srsFromAnki(card: Card, now: Long): SrsCard {
        val difficulty = difficultyFromEase(card.easeFactor)
        val days = max(1, card.interval).toDouble()
        return when (card.type) {
            2 -> SrsCard(
                state = CardState.REVIEW,
                step = 0,
                stability = days,
                difficulty = difficulty,
                dueMs = now,
                lastReviewMs = now - (days * FsrsScheduler.DAY_MS).toLong(),
                reps = card.reps,
                lapses = card.lapses,
            )
            3 -> SrsCard(
                state = CardState.RELEARNING,
                step = 0,
                stability = days,
                difficulty = difficulty,
                dueMs = now,
                lastReviewMs = if (card.interval > 0) now - (days * FsrsScheduler.DAY_MS).toLong() else null,
                reps = card.reps,
                lapses = card.lapses,
            )
            1 -> SrsCard(
                state = CardState.LEARNING,
                step = 0,
                stability = null,
                difficulty = null,
                dueMs = now,
                reps = card.reps,
                lapses = card.lapses,
            )
            else -> SrsCard(state = CardState.LEARNING, step = 0, dueMs = now)
        }
    }

    /**
     * Approximate FSRS difficulty from Anki's ease factor (per-mille, 2500 = default):
     * ease 1300 -> 10 (hardest), ease 2500 -> 5.2, ease 3000 -> 3.2.
     */
    private fun difficultyFromEase(ease: Int): Double =
        min(10.0, max(1.0, 10.0 - (ease - 1300) / 250.0))
}
