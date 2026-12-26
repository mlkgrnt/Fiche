package app.fiche.data

import app.fiche.apkg.ApkgExporter
import app.fiche.apkg.ExportCard
import app.fiche.apkg.ExportDeck
import app.fiche.apkg.ExportMediaFile
import app.fiche.apkg.ExportNote
import app.fiche.apkg.ExportNoteType
import app.fiche.apkg.ExportPackage
import app.fiche.apkg.ExportRevlog
import app.fiche.apkg.ExportStats
import app.fiche.apkg.ExportTemplate
import app.fiche.apkg.Card as AnkiCard
import app.fiche.apkg.Revlog as AnkiRevlog
import app.fiche.apkg.SqlDriver
import app.fiche.render.CardLayout
import app.fiche.render.CustomField
import app.fiche.render.FieldMapping
import app.fiche.render.FieldRole
import app.fiche.render.NoteContent
import app.fiche.srs.CardState
import app.fiche.srs.Rating
import app.fiche.srs.ReviewLog
import app.fiche.srs.SrsCard
import java.io.File
import java.io.OutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import org.json.JSONArray
import org.json.JSONObject

// ------------------------------------------------------------------ export snapshot (store → writer)

data class ExportDeckRow(val id: Long, val name: String)

data class ExportNoteTypeRow(
    val packageName: String,
    val name: String,
    val isCloze: Boolean,
    val fields: List<String>,
    val mapping: FieldMapping,
)

data class ExportNoteRow(
    val id: Long,
    val guid: String,
    val noteType: String,
    val packageName: String,
    val rawFields: List<String>?,
    val content: NoteContent,
    val tags: List<String>,
    val createdAt: Long,
)

data class ExportCardRow(
    val id: Long,
    val noteId: Long,
    val deckId: Long,
    val ord: Int,
    val srs: SrsCard,
    val suspended: Boolean,
    val createdAt: Long,
)

data class ExportRevlogRow(val id: Long, val cardId: Long, val log: ReviewLog)

data class ExportSnapshot(
    val packages: List<String>,
    val decks: List<ExportDeckRow>,
    val noteTypes: List<ExportNoteTypeRow>,
    val notes: List<ExportNoteRow>,
    val cards: List<ExportCardRow>,
    val revlogs: List<ExportRevlogRow>,
    val packageConfigs: List<FichePackageConfigExtension>,
)

// ------------------------------------------------------------------ Fiche extension (exact round trip)

data class FicheNoteTypeExtension(
    val packageName: String,
    val name: String,
    val fields: List<String>,
    val isCloze: Boolean,
    val mapping: FieldMapping,
)

data class FicheCardProgress(
    val guid: String,
    val ord: Int,
    val srs: SrsCard,
    val suspended: Boolean,
)

data class FicheRevlogExtension(
    val cardGuid: String,
    val ord: Int,
    val log: ReviewLog,
)

data class FichePackageConfigExtension(
    val packageName: String,
    val alias: String?,
    val config: PackageConfig,
)

data class FicheExportExtension(
    val version: Int = 1,
    val exportedAtMs: Long,
    val noteTypes: List<FicheNoteTypeExtension> = emptyList(),
    val cards: List<FicheCardProgress> = emptyList(),
    val revlogs: List<FicheRevlogExtension> = emptyList(),
    val packageConfigs: List<FichePackageConfigExtension> = emptyList(),
)

object FicheExtensionCodec {
    const val FORMAT = "fiche-export"
    const val VERSION = 1

    fun encode(ext: FicheExportExtension): String = JSONObject().apply {
        put("format", FORMAT)
        put("version", ext.version)
        put("exportedAtMs", ext.exportedAtMs)
        put("noteTypes", JSONArray().apply {
            for (nt in ext.noteTypes) {
                put(JSONObject().apply {
                    put("packageName", nt.packageName)
                    put("name", nt.name)
                    put("fields", JSONArray().apply { nt.fields.forEach { put(it) } })
                    put("isCloze", nt.isCloze)
                    put("roles", FicheStore.encodeMappingRoles(nt.mapping))
                    put("layout", nt.mapping.layout.name)
                    put("customFields", FicheStore.encodeCustomFields(nt.mapping.customFields))
                    put("choiceSpec", FicheStore.encodeChoiceSpec(nt.mapping.choiceSpec))
                })
            }
        })
        put("cards", JSONArray().apply {
            for (card in ext.cards) {
                put(JSONObject().apply {
                    put("guid", card.guid)
                    put("ord", card.ord)
                    put("state", card.srs.state.value)
                    put("step", card.srs.step)
                    card.srs.stability?.let { put("stability", it) }
                    card.srs.difficulty?.let { put("difficulty", it) }
                    put("dueMs", card.srs.dueMs)
                    card.srs.lastReviewMs?.let { put("lastReviewMs", it) }
                    put("reps", card.srs.reps)
                    put("lapses", card.srs.lapses)
                    put("suspended", card.suspended)
                })
            }
        })
        put("revlogs", JSONArray().apply {
            for (r in ext.revlogs) {
                put(JSONObject().apply {
                    put("guid", r.cardGuid)
                    put("ord", r.ord)
                    put("rating", r.log.rating.value)
                    put("reviewedAtMs", r.log.reviewedAtMs)
                    r.log.durationMs?.let { put("durationMs", it) }
                    put("stateBefore", r.log.stateBefore.value)
                    put("stateAfter", r.log.stateAfter.value)
                    put("stability", r.log.stability)
                    put("difficulty", r.log.difficulty)
                    put("dueMs", r.log.dueMs)
                })
            }
        })
        put("packageConfigs", JSONArray().apply {
            for (pc in ext.packageConfigs) {
                put(JSONObject().apply {
                    put("packageName", pc.packageName)
                    pc.alias?.let { put("alias", it) }
                    put("config", FicheStore.encodePackageConfig(pc.config))
                })
            }
        })
    }.toString()

    fun decode(raw: String?): FicheExportExtension? {
        if (raw.isNullOrBlank()) return null
        return try {
            val o = JSONObject(raw)
            if (o.optString("format") != FORMAT || o.optInt("version", 0) != VERSION) return null
            val noteTypes = ArrayList<FicheNoteTypeExtension>()
            o.optJSONArray("noteTypes")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val n = arr.optJSONObject(i) ?: continue
                    val fields = FicheStore.decodeStringArray(n.optJSONArray("fields")?.toString())
                    val customs = FicheStore.decodeCustomFields(n.optString("customFields"))
                    val layout = runCatching { CardLayout.valueOf(n.optString("layout")) }.getOrDefault(CardLayout.FIELDS)
                    val mapping = FicheStore.decodeMapping(
                        fields = fields,
                        rolesRaw = n.optString("roles"),
                        customFields = customs,
                        layout = layout,
                        choiceSpec = FicheStore.decodeChoiceSpec(n.optString("choiceSpec")),
                    )
                    noteTypes += FicheNoteTypeExtension(
                        packageName = n.optString("packageName"),
                        name = n.optString("name"),
                        fields = fields,
                        isCloze = n.optBoolean("isCloze", false),
                        mapping = mapping,
                    )
                }
            }
            val cards = ArrayList<FicheCardProgress>()
            o.optJSONArray("cards")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val c = arr.optJSONObject(i) ?: continue
                    val guid = c.optString("guid")
                    if (guid.isEmpty()) continue
                    cards += FicheCardProgress(
                        guid = guid,
                        ord = c.optInt("ord", 0),
                        srs = SrsCard(
                            state = CardState.of(c.optInt("state", 1)),
                            step = c.optInt("step", 0),
                            stability = if (c.has("stability")) c.optDouble("stability").takeIf { !it.isNaN() } else null,
                            difficulty = if (c.has("difficulty")) c.optDouble("difficulty").takeIf { !it.isNaN() } else null,
                            dueMs = c.optLong("dueMs", 0L),
                            lastReviewMs = if (c.has("lastReviewMs")) c.optLong("lastReviewMs") else null,
                            reps = c.optInt("reps", 0),
                            lapses = c.optInt("lapses", 0),
                        ),
                        suspended = c.optBoolean("suspended", false),
                    )
                }
            }
            val revlogs = ArrayList<FicheRevlogExtension>()
            o.optJSONArray("revlogs")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val r = arr.optJSONObject(i) ?: continue
                    val rating = runCatching { Rating.of(r.optInt("rating", 0)) }.getOrNull() ?: continue
                    revlogs += FicheRevlogExtension(
                        cardGuid = r.optString("guid"),
                        ord = r.optInt("ord", 0),
                        log = ReviewLog(
                            rating = rating,
                            reviewedAtMs = r.optLong("reviewedAtMs", 0L),
                            durationMs = if (r.has("durationMs")) r.optLong("durationMs") else null,
                            stateBefore = CardState.of(r.optInt("stateBefore", 1)),
                            stateAfter = CardState.of(r.optInt("stateAfter", 1)),
                            stability = r.optDouble("stability", 0.0),
                            difficulty = r.optDouble("difficulty", 5.0),
                            dueMs = r.optLong("dueMs", r.optLong("reviewedAtMs", 0L)),
                        ),
                    )
                }
            }
            val configs = ArrayList<FichePackageConfigExtension>()
            o.optJSONArray("packageConfigs")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val p = arr.optJSONObject(i) ?: continue
                    val pkg = p.optString("packageName")
                    if (pkg.isEmpty()) continue
                    val cfg = runCatching { FicheStore.decodePackageConfig(p.optString("config")) }.getOrDefault(PackageConfig())
                    configs += FichePackageConfigExtension(
                        packageName = pkg,
                        alias = p.optString("alias").takeIf { it.isNotEmpty() && p.has("alias") },
                        config = cfg,
                    )
                }
            }
            FicheExportExtension(
                version = o.optInt("version", VERSION),
                exportedAtMs = o.optLong("exportedAtMs", 0L),
                noteTypes = noteTypes,
                cards = cards,
                revlogs = revlogs,
                packageConfigs = configs,
            )
        } catch (t: Throwable) {
            null
        }
    }
}

// ------------------------------------------------------------------ Anki schedule mapping

object AnkiScheduleMapper {
    const val DAY_MS = 86_400_000L
    private val FSRS_S = Regex("\"s\"\\s*:\\s*([-+0-9.eE]+)")
    private val FSRS_D = Regex("\"d\"\\s*:\\s*([-+0-9.eE]+)")

    private fun fsrsData(data: String): Pair<Double?, Double?> {
        if (data.isBlank()) return null to null
        val s = FSRS_S.find(data)?.groupValues?.getOrNull(1)?.toDoubleOrNull()
        val d = FSRS_D.find(data)?.groupValues?.getOrNull(1)?.toDoubleOrNull()
        return s?.takeIf { it > 0.0 && it.isFinite() } to d?.takeIf { it in 1.0..10.0 && it.isFinite() }
    }

    fun difficultyFromEase(ease: Int): Double {
        val e = if (ease <= 0) 2500 else ease
        return (10.0 - (e - 1300) / 250.0).coerceIn(1.0, 10.0)
    }

    fun easeFromDifficulty(difficulty: Double?): Int {
        val d = (difficulty ?: 5.2).coerceIn(1.0, 10.0)
        return (1300.0 + (10.0 - d) * 250.0).roundToInt().coerceIn(1300, 5000)
    }

    /** Converts one Anki card row into Fiche's FSRS card state, preserving due dates and learned flags. */
    fun fromAnki(
        card: AnkiCard,
        crtSec: Long,
        now: Long,
        latestReviewMs: Long? = null,
    ): SrsCard {
        val (fsrsS, fsrsD) = fsrsData(card.data)
        val easeDifficulty = difficultyFromEase(card.easeFactor)
        val reviewDueMs = (crtSec * 1000L) + maxOf(0L, if (card.originalDeckId != 0L && card.originalDue > 0) card.originalDue else card.due) * DAY_MS
        val learningDueMs = if (card.due > 100_000_000L) card.due * 1000L else now
        return when (card.type) {
            2 -> {
                val days = maxOf(1, card.interval).toDouble()
                val stability = fsrsS ?: days
                val difficulty = fsrsD ?: easeDifficulty
                SrsCard(
                    state = CardState.REVIEW,
                    step = 0,
                    stability = stability,
                    difficulty = difficulty,
                    dueMs = reviewDueMs,
                    lastReviewMs = latestReviewMs ?: minOf(now, reviewDueMs - days.toLong() * DAY_MS).coerceAtLeast(0L),
                    reps = card.reps,
                    lapses = card.lapses,
                )
            }
            3 -> {
                val days = maxOf(1, card.interval).toDouble()
                val stability = fsrsS ?: days
                val difficulty = fsrsD ?: easeDifficulty
                SrsCard(
                    state = CardState.RELEARNING,
                    step = 0,
                    stability = stability,
                    difficulty = difficulty,
                    dueMs = learningDueMs,
                    lastReviewMs = latestReviewMs ?: minOf(now, learningDueMs).coerceAtLeast(0L),
                    reps = card.reps,
                    lapses = card.lapses,
                )
            }
            1 -> {
                val studied = card.reps > 0 || latestReviewMs != null || fsrsS != null
                SrsCard(
                    state = CardState.LEARNING,
                    step = 0,
                    stability = fsrsS,
                    difficulty = fsrsD,
                    dueMs = learningDueMs,
                    lastReviewMs = latestReviewMs ?: if (studied) now else null,
                    reps = card.reps,
                    lapses = card.lapses,
                )
            }
            else -> SrsCard(state = CardState.LEARNING, step = 0, dueMs = now)
        }
    }

    /** Converts an Anki revlog row into a Fiche review log (returns null for non-grade rows). */
    fun fromAnkiRevlog(revlog: AnkiRevlog): ReviewLog? {
        if (revlog.id <= 0L || revlog.ease !in 1..4) return null
        val rating = Rating.of(revlog.ease)
        val (before, after) = when (revlog.type) {
            0 -> CardState.LEARNING to if (revlog.interval > 0) CardState.REVIEW else CardState.LEARNING
            1 -> CardState.REVIEW to CardState.REVIEW
            2 -> CardState.RELEARNING to CardState.RELEARNING
            else -> CardState.REVIEW to CardState.REVIEW
        }
        val days = abs(revlog.interval).toDouble().coerceAtLeast(0.1)
        return ReviewLog(
            rating = rating,
            reviewedAtMs = revlog.id,
            durationMs = revlog.timeMs.toLong().coerceAtLeast(0L),
            stateBefore = before,
            stateAfter = after,
            stability = days,
            difficulty = difficultyFromEase(revlog.factor),
            dueMs = revlog.id + if (revlog.interval > 0) revlog.interval * DAY_MS else 0L,
        )
    }

    /**
     * Converts Fiche's FSRS state to Anki legacy card columns.
     * Review cards use a day offset from [crtMs] (local day start in ms); learning cards use epoch
     * seconds. FSRS memory state is also written to cards.data as {s, d} (Anki's own FSRS keys).
     */
    fun toExportCard(
        row: ExportCardRow,
        crtMs: Long,
        exportId: Long,
        exportNoteId: Long,
        exportDeckId: Long,
        nowMs: Long,
    ): ExportCard {
        val srs = row.srs
        val isNew = srs.lastReviewMs == null && srs.reps == 0 && srs.stability == null
        val dataJson = if (!isNew && srs.stability != null && srs.difficulty != null) {
            String.format(Locale.US, "{\"s\":%.6f,\"d\":%.6f}", srs.stability, srs.difficulty)
        } else ""
        var type: Int
        var queue: Int
        var due: Long
        var interval = 0
        when {
            isNew -> {
                type = 0; queue = 0; due = 0L
            }
            srs.state == CardState.REVIEW -> {
                type = 2; queue = 2
                due = ((srs.dueMs - crtMs).floorDiv(DAY_MS)).coerceAtLeast(0L)
                interval = (srs.stability ?: 1.0).roundToInt().coerceAtLeast(1)
            }
            srs.state == CardState.RELEARNING -> {
                type = 3; queue = 1
                due = (srs.dueMs / 1000L).coerceAtLeast(0L)
                interval = (srs.stability ?: 1.0).roundToInt().coerceAtLeast(1)
            }
            else -> {
                type = 1; queue = 1
                due = (srs.dueMs / 1000L).coerceAtLeast(0L)
            }
        }
        if (row.suspended) queue = -1
        return ExportCard(
            id = exportId,
            noteId = exportNoteId,
            deckId = exportDeckId,
            ord = row.ord,
            type = type,
            queue = queue,
            due = due,
            interval = interval,
            easeFactor = if (isNew) 0 else easeFromDifficulty(srs.difficulty),
            reps = if (isNew) 0 else srs.reps,
            lapses = if (isNew) 0 else srs.lapses,
            dataJson = dataJson,
        )
    }

    fun toExportRevlog(row: ExportRevlogRow, exportId: Long, exportCardId: Long): ExportRevlog {
        val log = row.log
        val days = ((log.dueMs - log.reviewedAtMs).toDouble() / DAY_MS).roundToInt()
        val type = when (log.stateAfter) {
            CardState.LEARNING -> 0
            CardState.REVIEW -> if (log.stateBefore == CardState.RELEARNING) 2 else 1
            CardState.RELEARNING -> 2
        }
        return ExportRevlog(
            id = exportId,
            cardId = exportCardId,
            ease = log.rating.value,
            interval = if (days > 0) days else 0,
            lastInterval = 0,
            factor = easeFromDifficulty(log.difficulty),
            timeMs = (log.durationMs ?: 0L).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt(),
            type = type,
        )
    }
}

// ------------------------------------------------------------------ Package exporter

class PackageExporter(
    private val store: FicheStore,
    private val sqlDriver: SqlDriver,
) {
    fun export(
        packageName: String?,
        mediaDir: File,
        workDir: File,
        output: OutputStream,
        nowMs: Long = System.currentTimeMillis(),
    ): ExportStats {
        val snapshot = store.exportSnapshot(packageName)
        val zone = ZoneId.systemDefault()
        val crtMs = LocalDate.ofInstant(Instant.ofEpochMilli(nowMs), zone).atStartOfDay(zone).toInstant().toEpochMilli()
        val crtSec = crtMs / 1000L

        val usedTypeKeys = snapshot.notes.map { it.packageName to it.noteType }.toSet()
        val typeRows = snapshot.noteTypes.filter { (it.packageName to it.name) in usedTypeKeys }
        val typeNames = typeRows.groupingBy { it.name }.eachCount()
        val usedNames = HashSet<String>()
        val exportTypes = ArrayList<ExportNoteType>()
        val typeIdByKey = HashMap<Pair<String, String>, Long>()
        typeRows.forEachIndexed { index, row ->
            val id = NOTE_TYPE_ID_BASE + index
            var name = row.name.ifBlank { "Note Type " + (index + 1) }
            if ((typeNames[row.name] ?: 0) > 1) name = name + " · " + row.packageName
            if (name in usedNames) name = name + " #" + (index + 1)
            usedNames += name
            exportTypes += ExportNoteType(
                id = id,
                name = name,
                isCloze = row.isCloze,
                fields = uniqueFieldNames(row.fields),
                templates = buildTemplates(row, uniqueFieldNames(row.fields)),
            )
            typeIdByKey[row.packageName to row.name] = id
        }
        val mappingByKey = typeRows.associateBy { it.packageName to it.name }

        val deckIdByOld = HashMap<Long, Long>()
        val exportDecks = snapshot.decks.mapIndexed { index, deck ->
            val id = DECK_ID_BASE + index
            deckIdByOld[deck.id] = id
            ExportDeck(id, deck.name)
        }
        val noteIdByOld = HashMap<Long, Long>()
        val exportNotes = snapshot.notes.map { note ->
            val key = note.packageName to note.noteType
            val typeRow = mappingByKey[key] ?: snapshot.noteTypes.firstOrNull { it.name == note.noteType }
            val mapping = typeRow?.mapping
            val raw = note.rawFields?.takeIf { it.size == (mapping?.fields?.size ?: it.size) }
                ?: reconstructFields(mapping, note.content, note.rawFields?.size)
            val fields = if (typeRow != null) {
                (0 until typeRow.fields.size).map { raw.getOrElse(it) { "" } }
            } else raw
            val exportId = NOTE_ID_BASE + note.id
            noteIdByOld[note.id] = exportId
            ExportNote(
                id = exportId,
                guid = note.guid,
                noteTypeId = typeIdByKey[key] ?: typeIdByKey.entries.firstOrNull { it.key.second == note.noteType }?.value ?: NOTE_TYPE_ID_BASE,
                fields = fields,
                tags = note.tags,
                modifiedSec = note.createdAt / 1000L,
            )
        }
        val cardIdByOld = HashMap<Long, Long>()
        val exportCards = ArrayList<ExportCard>()
        for (card in snapshot.cards) {
            val noteId = noteIdByOld[card.noteId] ?: continue
            val deckId = deckIdByOld[card.deckId] ?: continue
            val exportId = CARD_ID_BASE + card.id
            cardIdByOld[card.id] = exportId
            exportCards += AnkiScheduleMapper.toExportCard(card, crtMs, exportId, noteId, deckId, nowMs)
        }
        val usedRevlogIds = HashSet<Long>()
        val exportRevlogs = ArrayList<ExportRevlog>()
        for (row in snapshot.revlogs) {
            val cardId = cardIdByOld[row.cardId] ?: continue
            var id = row.log.reviewedAtMs.coerceAtLeast(1L)
            while (!usedRevlogIds.add(id)) id++
            exportRevlogs += AnkiScheduleMapper.toExportRevlog(row, id, cardId)
        }

        val cardRowById = snapshot.cards.associateBy { it.id }
        val noteRowById = snapshot.notes.associateBy { it.id }
        val extension = FicheExportExtension(
            exportedAtMs = nowMs,
            noteTypes = typeRows.map { row ->
                FicheNoteTypeExtension(row.packageName, row.name, row.fields, row.isCloze, row.mapping)
            },
            cards = snapshot.cards.mapNotNull { card ->
                val note = noteRowById[card.noteId] ?: return@mapNotNull null
                FicheCardProgress(note.guid, card.ord, card.srs, card.suspended)
            },
            revlogs = snapshot.revlogs.mapNotNull { row ->
                val card = cardRowById[row.cardId] ?: return@mapNotNull null
                val note = noteRowById[card.noteId] ?: return@mapNotNull null
                FicheRevlogExtension(note.guid, card.ord, row.log)
            },
            packageConfigs = snapshot.packageConfigs,
        )
        val exportPackage = ExportPackage(
            crtSec = crtSec,
            nowMs = nowMs,
            noteTypes = exportTypes,
            decks = exportDecks,
            notes = exportNotes,
            cards = exportCards,
            revlogs = exportRevlogs,
            ficheExtensionJson = FicheExtensionCodec.encode(extension),
        )
        val mediaFiles = mediaDir.listFiles()
            ?.filter { it.isFile }
            ?.sortedBy { it.name }
            ?.map { ExportMediaFile(it.name, it) }
            .orEmpty()
        return ApkgExporter(sqlDriver, workDir).export(exportPackage, mediaFiles, output)
    }

    private fun uniqueFieldNames(fields: List<String>): List<String> {
        val out = LinkedHashSet<String>()
        val result = ArrayList<String>()
        fields.forEachIndexed { i, raw ->
            val base = raw.trim().ifBlank { "字段 " + (i + 1) }
            var name = base
            var n = 2
            while (!out.add(name)) {
                name = base + " " + n
                n++
            }
            result += name
        }
        return result
    }

    private fun buildTemplates(row: ExportNoteTypeRow, names: List<String>): List<ExportTemplate> {
        if (names.isEmpty()) return listOf(ExportTemplate("Card 1", "{{Front}}", "{{Back}}"))
        val mapping = row.mapping
        fun ref(i: Int): String = "{{" + names.getOrElse(i) { names.first() } + "}}"
        if (row.isCloze) {
            val wordIdx = mapping.indexOfRole(FieldRole.WORD) ?: 0
            val q = "{{cloze:" + names[wordIdx] + "}}"
            val extras = names.indices.filter { it != wordIdx }.joinToString("") { i ->
                "{{#" + names[i] + "}}<br>{{" + names[i] + "}}{{/" + names[i] + "}}"
            }
            return listOf(ExportTemplate("Card 1", q, q + extras))
        }
        val wordIdx = mapping.indexOfRole(FieldRole.WORD)?.takeIf { it in names.indices } ?: 0
        val spec = if (mapping.layout == CardLayout.CHOICE) mapping.choiceSpec else null
        val choiceFrontIndices = if (spec != null) {
            (spec.optionFields + spec.optionsTextFields).filter { it in names.indices }
        } else emptyList()
        val frontIndices = (listOf(wordIdx) + choiceFrontIndices).distinct()
        val front = frontIndices.joinToString("<br>") { ref(it) }
        val backIndices = names.indices.filter { it != wordIdx && it !in choiceFrontIndices }
        val back = "{{FrontSide}}<hr id=answer>" + backIndices.joinToString("<br>") { ref(it) }
        return listOf(ExportTemplate("Card 1", front, back.ifEmpty { "{{FrontSide}}" }))
    }

    private fun reconstructFields(mapping: FieldMapping?, content: NoteContent, fallbackSize: Int?): List<String> {
        if (mapping == null) {
            val size = fallbackSize ?: 2
            val out = MutableList(size) { "" }
            if (size > 0) out[0] = content.word
            if (size > 1) out[1] = content.definition.ifBlank { content.translation }
            return out
        }
        val out = MutableList(mapping.fields.size) { "" }
        fun putRole(role: FieldRole, value: String) {
            if (value.isEmpty()) return
            mapping.indexOfRole(role)?.let { out[it] = value }
        }
        putRole(FieldRole.WORD, content.word)
        putRole(FieldRole.DEFINITION, content.definition)
        putRole(FieldRole.TRANSLATION, content.translation)
        putRole(FieldRole.EXAMPLE, content.example)
        putRole(FieldRole.PRONUNCIATION, content.pronunciation)
        putRole(FieldRole.IMAGE, content.image)
        for (extra in content.extras) {
            val index = extra.role?.let { mapping.indexOfRole(it) } ?: mapping.indexOfCustom(extra.key)
            if (index != null && index in out.indices) out[index] = extra.value
        }
        val choice = content.choice
        val spec = if (mapping.layout == CardLayout.CHOICE) mapping.choiceSpec else null
        if (choice != null && spec != null) {
            spec.optionFields.forEachIndexed { i, fieldIndex ->
                if (fieldIndex in out.indices) out[fieldIndex] = choice.options.getOrNull(i)?.text.orEmpty()
            }
            if (spec.optionsTextFields.isNotEmpty() && spec.answerFields.isEmpty()) {
                val lines = choice.options.mapIndexed { i, option ->
                    (if (i in choice.correctIndices) "*" else "") + option.text
                }
                spec.optionsTextFields.firstOrNull()?.takeIf { it in out.indices }?.let { out[it] = lines.joinToString("\n") }
            } else {
                spec.optionsTextFields.firstOrNull()?.takeIf { it in out.indices }?.let { idx ->
                    out[idx] = choice.options.joinToString("<br>") { it.text }
                }
                spec.answerFields.firstOrNull()?.takeIf { it in out.indices }?.let { idx ->
                    out[idx] = choice.correctIndices.sorted().joinToString(", ") { i ->
                        choice.options.getOrNull(i)?.label ?: ('A' + i).toString()
                    }
                }
            }
        }
        return out
    }

    private companion object {
        const val NOTE_TYPE_ID_BASE = 1_710_000_000_000L
        const val DECK_ID_BASE = 1_720_000_000_000L
        const val NOTE_ID_BASE = 1_730_000_000_000L
        const val CARD_ID_BASE = 1_740_000_000_000L
    }
}
