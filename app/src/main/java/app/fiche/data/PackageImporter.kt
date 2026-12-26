package app.fiche.data

import app.fiche.apkg.ApkgPackage
import app.fiche.apkg.ApkgParser
import app.fiche.apkg.NoteTypeKind
import app.fiche.render.FieldMapping
import java.io.File
import java.util.zip.ZipFile

/**
 * Opens an .apkg file into an [ImportSession]: first [ImportSession.preview] shows the note
 * types with guessed mappings, then [ImportSession.commit] writes the chosen mappings to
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

    /** Optional Fiche export extension: exact FSRS state, review logs and tuned mappings. */
    private val extension: FicheExportExtension? = readExtension()

    private fun readExtension(): FicheExportExtension? = runCatching {
        ZipFile(apkgFile).use { zip ->
            val entry = zip.getEntry("fiche_progress.json") ?: return@use null
            val raw = zip.getInputStream(entry).bufferedReader(Charsets.UTF_8).use { it.readText() }
            FicheExtensionCodec.decode(raw)
        }
    }.getOrNull()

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

    private fun embeddedMapping(pkgNames: Collection<String>, typeName: String, fields: List<String>): FieldMapping? {
        val ext = extension ?: return null
        return pkgNames.sorted().firstNotNullOfOrNull { pkg ->
            ext.noteTypes.firstOrNull { it.packageName == pkg && it.name == typeName && it.fields == fields }?.mapping
        }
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
            // Re-importing the same .apkg keeps the user's tuned mapping (or the extension mapping
            // from a Fiche export) as long as the raw field list is unchanged.
            val pkgNames = packages[nt.id].orEmpty()
            val sample = samplesByType[nt.id] ?: emptyList()
            val saved = embeddedMapping(pkgNames, nt.name, nt.fields)
                ?: pkgNames.sorted().firstNotNullOfOrNull { existingMapping(it, nt.name, nt.fields) }
            NoteTypePreview(
                id = nt.id,
                name = nt.name,
                isCloze = isCloze,
                fields = nt.fields,
                mapping = saved ?: FieldMapping.guess(nt.name, isCloze, nt.fields, sample),
                noteCount = countsByType[nt.id] ?: 0,
                sampleFields = sample,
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
            hasFicheProgress = extension != null,
        )
    }

    /**
     * Writes notes, cards, decks and media. Re-importing the same notes (same guid) updates their
     * content while keeping existing card schedules. Fresh cards receive Anki's scheduling state
     * (or Fiche's exact FSRS state when the package has a fiche_progress.json extension), and
     * review logs are imported idempotently so statistics survive migration without duplication.
     */
    fun commit(mappings: Map<Long, FieldMapping>): ImportResult {
        val now = System.currentTimeMillis()
        val cardsByNote = pkg.cards.groupBy { it.noteId }
        val sampleByType = HashMap<Long, List<String>>()
        for (note in pkg.notes) if (note.noteTypeId !in sampleByType) sampleByType[note.noteTypeId] = note.fields
        val deckIdByPkgId = HashMap<Long, Long>()
        val deckNameByPkgId = pkg.decks.associate { it.id to it.name }
        val packagesByType = HashMap<Long, MutableSet<String>>()
        val packagesHint = packagesByType()
        val mappingByType = HashMap<Long, FieldMapping>()
        val seenTypes = HashSet<Long>()
        val decksTouched = HashSet<Long>()
        val ext = extension
        val extCardsByKey = ext?.cards.orEmpty().associateBy { it.guid to it.ord }
        val extRevlogsByKey = ext?.revlogs.orEmpty().groupBy { it.cardGuid to it.ord }
        val latestReviewByPkgCard = pkg.revlogs.groupBy { it.cardId }.mapValues { (_, rows) -> rows.maxOf { it.id } }
        val pkgCardToFicheCard = HashMap<Long, Long>()
        val noteIdByGuid = HashMap<String, Long>()
        var notesAdded = 0
        var notesUpdated = 0
        var cardsAdded = 0
        var cardsSkipped = 0
        var progressImported = 0
        var reviewsAdded = 0

        fun mappingFor(typeId: Long): FieldMapping? {
            mappingByType[typeId]?.let { return it }
            val noteType = pkg.noteTypes.firstOrNull { it.id == typeId } ?: return null
            val isCloze = noteType.kind == NoteTypeKind.CLOZE
            val hintPackages = packagesHint[typeId].orEmpty()
            val resolved = mappings[typeId]
                ?: embeddedMapping(hintPackages, noteType.name, noteType.fields)
                ?: hintPackages.sorted()
                    .firstNotNullOfOrNull { existingMapping(it, noteType.name, noteType.fields) }
                ?: FieldMapping.guess(noteType.name, isCloze, noteType.fields, sampleByType[typeId] ?: emptyList())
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
                noteIdByGuid[note.guid] = noteId

                for (card in cards) {
                    val deckId: Long = deckIdByPkgId[card.deckId]
                        ?: defaultDeckId
                        ?: store.findOrCreateDeck("Default", now).also { defaultDeckId = it }
                    val deckName = deckNameByPkgId[card.deckId] ?: "Default"
                    packagesByType.getOrPut(noteType.id) { HashSet() }.add(deckName.substringBefore("::"))
                    val existingCardId = store.cardIdFor(noteId, card.ord)
                    val ficheCardId: Long?
                    if (existingCardId == null) {
                        val extProgress = extCardsByKey[note.guid to card.ord]
                        val srs = extProgress?.srs ?: AnkiScheduleMapper.fromAnki(
                            card = card,
                            crtSec = pkg.crt,
                            now = now,
                            latestReviewMs = latestReviewByPkgCard[card.id],
                        )
                        val suspended = extProgress?.suspended ?: (card.queue < 0)
                        val created = store.insertCardIfAbsent(
                            noteId = noteId,
                            deckId = deckId,
                            ord = card.ord,
                            srs = srs,
                            suspended = suspended,
                            now = now,
                        )
                        ficheCardId = store.cardIdFor(noteId, card.ord)
                        if (created) {
                            cardsAdded++
                            decksTouched.add(deckId)
                            val learned = !srs.isFresh() || suspended
                            if (learned) progressImported++
                        } else {
                            cardsSkipped++
                        }
                    } else {
                        ficheCardId = existingCardId
                        cardsSkipped++
                    }
                    ficheCardId?.let { pkgCardToFicheCard[card.id] = it }
                }
            }

            // Review history: the extension carries exact Fiche logs; for plain Anki packages,
            // convert Anki revlog rows. Both paths dedupe on (card, timestamp, rating).
            val extensionLogKeys = HashSet<Pair<String, Int>>()
            if (ext != null) {
                for ((key, logs) in extRevlogsByKey) {
                    val noteId = noteIdByGuid[key.first] ?: store.findNoteIdByGuid(key.first) ?: continue
                    val cardId = store.cardIdFor(noteId, key.second) ?: continue
                    extensionLogKeys += key
                    for (item in logs) {
                        if (store.insertRevlogIfAbsent(cardId, item.log)) reviewsAdded++
                    }
                }
            }
            for (rev in pkg.revlogs) {
                val pkgCard = pkg.cards.firstOrNull { it.id == rev.cardId } ?: continue
                val note = pkg.notes.firstOrNull { it.id == pkgCard.noteId } ?: continue
                if ((note.guid to pkgCard.ord) in extensionLogKeys) continue
                val cardId = pkgCardToFicheCard[rev.cardId] ?: continue
                val log = AnkiScheduleMapper.fromAnkiRevlog(rev) ?: continue
                if (store.insertRevlogIfAbsent(cardId, log)) reviewsAdded++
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
            ext?.packageConfigs?.forEach { pc ->
                store.savePackageConfig(pc.packageName, pc.config)
                store.setPackageAlias(pc.packageName, pc.alias)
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
            progressImported = progressImported,
            reviewsAdded = reviewsAdded,
        )
    }

    private fun app.fiche.srs.SrsCard.isFresh(): Boolean =
        state == app.fiche.srs.CardState.LEARNING && lastReviewMs == null && reps == 0 && stability == null

    override fun close() {
        runCatching { pkg.close() }
        workDir.deleteRecursively()
    }
}
