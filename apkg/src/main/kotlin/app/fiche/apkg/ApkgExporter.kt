package app.fiche.apkg

import java.io.BufferedOutputStream
import java.io.File
import java.io.OutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject

/**
 * Writes an Anki-importable legacy package (container meta=2, collection.anki21 schema 11) with
 * cards, Anki scheduling columns and review logs. Anki ignores the extra fiche_progress.json
 * entry, which lets Fiche restore exact FSRS state when the package is imported back.
 *
 * Pure JVM: the caller supplies a [SqlDriver] (Android framework SQLite on device, JDBC in tests).
 */
class ApkgExporter(
    private val sql: SqlDriver,
    private val workDir: File,
) {
    fun export(
        data: ExportPackage,
        mediaFiles: List<ExportMediaFile>,
        output: OutputStream,
    ): ExportStats {
        workDir.mkdirs()
        val dbFile = File(workDir, "export-" + System.nanoTime() + ".sqlite")
        try {
            writeDatabase(dbFile, data)
            val validMedia = mediaFiles
                .mapNotNull { media ->
                    val name = safeMediaName(media.name) ?: return@mapNotNull null
                    if (media.file.isFile) ExportMediaFile(name, media.file) else null
                }
                .distinctBy { it.name }

            ZipOutputStream(BufferedOutputStream(output)).use { zip ->
                fun putBytes(name: String, bytes: ByteArray) {
                    val entry = ZipEntry(name)
                    entry.time = data.nowMs
                    zip.putNextEntry(entry)
                    zip.write(bytes)
                    zip.closeEntry()
                }

                putBytes("meta", byteArrayOf(0x08, 0x02))
                val dbBytes = dbFile.readBytes()
                putBytes("collection.anki21", dbBytes)
                putBytes("collection.anki2", dbBytes)

                val mediaManifest = buildJsonObject {
                    validMedia.forEachIndexed { index, media ->
                        put(index.toString(), JsonPrimitive(media.name))
                    }
                }
                putBytes("media", Json.encodeToString(JsonObject.serializer(), mediaManifest).toByteArray(Charsets.UTF_8))
                validMedia.forEachIndexed { index, media ->
                    val entry = ZipEntry(index.toString())
                    entry.time = data.nowMs
                    zip.putNextEntry(entry)
                    media.file.inputStream().buffered().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
                data.ficheExtensionJson?.let { putBytes("fiche_progress.json", it.toByteArray(Charsets.UTF_8)) }
                zip.finish()
            }
            return ExportStats(
                noteTypes = data.noteTypes.size,
                decks = data.decks.size,
                notes = data.notes.size,
                cards = data.cards.size,
                revlogs = data.revlogs.size,
                media = validMedia.size,
            )
        } finally {
            dbFile.delete()
        }
    }

    private fun writeDatabase(dbFile: File, data: ExportPackage) {
        val nowSec = data.nowMs / 1000L
        val defaultDeckId = 1L
        val decks = if (data.decks.any { it.id == defaultDeckId }) {
            data.decks
        } else {
            listOf(ExportDeck(defaultDeckId, "Default")) + data.decks
        }
        val modelsJson = buildModels(data.noteTypes, data.nowMs, defaultDeckId)
        val decksJson = buildDecks(decks, nowSec)
        val confJson = buildConf(nowMs = data.nowMs, firstModelId = data.noteTypes.firstOrNull()?.id)
        val dconfJson = DEFAULT_DCONF

        sql.open(dbFile).use { s ->
            // One transaction keeps thousands of Android SQLite inserts fast (one fsync, not N).
            s.exec("BEGIN TRANSACTION")
            try {
                for (ddl in SCHEMA) s.exec(ddl)
                s.exec(
                "INSERT INTO col (id, crt, mod, scm, ver, dty, usn, ls, conf, models, decks, dconf, tags) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                listOf(
                    1L, data.crtSec, data.nowMs, data.nowMs, 11L, 0L, 0L, 0L,
                    confJson, modelsJson, decksJson, dconfJson, "{}",
                ),
                )
                for (note in data.notes) {
                val joined = note.fields.joinToString("\u001f")
                val firstField = note.fields.firstOrNull().orEmpty()
                val sortField = plainText(firstField)
                    s.exec(
                    "INSERT INTO notes (id, guid, mid, mod, usn, tags, flds, sfld, csum, flags, data) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    listOf(
                        note.id, note.guid, note.noteTypeId, note.modifiedSec ?: nowSec, -1L,
                        tagsText(note.tags), joined, sortField, checksum(sortField), 0L, "",
                    ),
                    )
                }
                var position = 1L
                for (card in data.cards) {
                    val cardDue = if (card.type == 0 && card.queue == 0) position++ else card.due
                    s.exec(
                    "INSERT INTO cards (id, nid, did, ord, mod, usn, type, queue, due, ivl, factor, reps, lapses, left, odue, odid, flags, data) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    listOf(
                        card.id, card.noteId, card.deckId, card.ord, nowSec, -1L,
                        card.type, card.queue, cardDue, card.interval, card.easeFactor,
                        card.reps, card.lapses, card.left, card.originalDue, card.originalDeckId,
                        card.flags, card.dataJson,
                    ),
                    )
                }
                for (log in data.revlogs) {
                    s.exec(
                    "INSERT INTO revlog (id, cid, usn, ease, ivl, lastIvl, factor, time, type) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    listOf(
                        log.id, log.cardId, -1L, log.ease, log.interval, log.lastInterval,
                        log.factor, log.timeMs, log.type,
                    ),
                    )
                }
                s.exec("COMMIT")
            } catch (t: Throwable) {
                runCatching { s.exec("ROLLBACK") }
                throw t
            }
        }
    }

    private fun buildModels(types: List<ExportNoteType>, nowMs: Long, deckId: Long): String {
        val obj = buildJsonObject {
            for (type in types) {
                val fields = type.fields.ifEmpty { listOf("Front", "Back") }
                val templates = type.templates.ifEmpty { listOf(defaultTemplate(type.isCloze, fields)) }
                val model = buildJsonObject {
                    put("css", JsonPrimitive(type.css))
                    put("did", JsonPrimitive(deckId))
                    put(
                        "flds",
                        buildJsonArray {
                            fields.forEachIndexed { index, name ->
                                add(
                                    buildJsonObject {
                                        put("name", JsonPrimitive(name))
                                        put("ord", JsonPrimitive(index))
                                        put("font", JsonPrimitive("Arial"))
                                        put("media", JsonArray(emptyList()))
                                        put("rtl", JsonPrimitive(false))
                                        put("size", JsonPrimitive(20))
                                        put("sticky", JsonPrimitive(false))
                                    },
                                )
                            }
                        },
                    )
                    put("id", JsonPrimitive(type.id))
                    put("latexPost", JsonPrimitive("\\end{document}"))
                    put("latexPre", JsonPrimitive(DEFAULT_LATEX_PRE))
                    put("latexsvg", JsonPrimitive(false))
                    put("mod", JsonPrimitive(nowMs / 1000L))
                    put("name", JsonPrimitive(type.name))
                    put(
                        "req",
                        buildJsonArray {
                            add(
                                buildJsonArray {
                                    add(JsonPrimitive(0))
                                    add(JsonPrimitive("all"))
                                    add(buildJsonArray { fields.indices.forEach { add(JsonPrimitive(it)) } })
                                },
                            )
                        },
                    )
                    put("sortf", JsonPrimitive(0))
                    put("tags", JsonArray(emptyList()))
                    put("type", JsonPrimitive(if (type.isCloze) 1 else 0))
                    put("usn", JsonPrimitive(-1))
                    put("vers", JsonArray(emptyList()))
                    put(
                        "tmpls",
                        buildJsonArray {
                            templates.forEachIndexed { index, template ->
                                add(
                                    buildJsonObject {
                                        put("name", JsonPrimitive(template.name.ifBlank { "Card " + (index + 1) }))
                                        put("qfmt", JsonPrimitive(template.qfmt))
                                        put("afmt", JsonPrimitive(template.afmt))
                                        put("ord", JsonPrimitive(index))
                                        put("bafmt", JsonPrimitive(""))
                                        put("bqfmt", JsonPrimitive(""))
                                        put("bfont", JsonPrimitive(""))
                                        put("bsize", JsonPrimitive(0))
                                        put("did", JsonPrimitive(deckId))
                                    },
                                )
                            }
                        },
                    )
                }
                put(type.id.toString(), model)
            }
        }
        return Json.encodeToString(JsonObject.serializer(), obj)
    }

    private fun defaultTemplate(isCloze: Boolean, fields: List<String>): ExportTemplate {
        if (isCloze) {
            val text = fields.first()
            val extra = fields.getOrNull(1)
            val afmt = "{{cloze:" + text + "}}" + if (extra != null) "{{#" + extra + "}}<br>{{" + extra + "}}{{/" + extra + "}}" else ""
            return ExportTemplate("Card 1", "{{cloze:" + text + "}}", afmt)
        }
        val front = fields.first()
        val back = fields.drop(1).joinToString("<br>") { "{{" + it + "}}" }
        return ExportTemplate(
            "Card 1",
            "{{" + front + "}}",
            "{{FrontSide}}<hr id=answer>" + back.ifEmpty { "{{" + front + "}}" },
        )
    }

    private fun buildDecks(decks: List<ExportDeck>, nowSec: Long): String {
        val obj = buildJsonObject {
            for (deck in decks) {
                val d = buildJsonObject {
                    put("collapsed", JsonPrimitive(false))
                    put("conf", JsonPrimitive(1))
                    put("desc", JsonPrimitive(""))
                    put("dyn", JsonPrimitive(0))
                    put("extendNew", JsonPrimitive(10))
                    put("extendRev", JsonPrimitive(50))
                    put("id", JsonPrimitive(deck.id))
                    put("lrnToday", JsonArray(listOf(JsonPrimitive(0), JsonPrimitive(0))))
                    put("mod", JsonPrimitive(nowSec))
                    put("name", JsonPrimitive(deck.name))
                    put("newToday", JsonArray(listOf(JsonPrimitive(0), JsonPrimitive(0))))
                    put("revToday", JsonArray(listOf(JsonPrimitive(0), JsonPrimitive(0))))
                    put("timeToday", JsonArray(listOf(JsonPrimitive(0), JsonPrimitive(0))))
                    put("usn", JsonPrimitive(-1))
                }
                put(deck.id.toString(), d)
            }
        }
        return Json.encodeToString(JsonObject.serializer(), obj)
    }

    private fun buildConf(nowMs: Long, firstModelId: Long?): String {
        val obj = buildJsonObject {
            put("activeDecks", buildJsonArray { add(JsonPrimitive(1)) })
            put("addToCur", JsonPrimitive(true))
            put("collapseTime", JsonPrimitive(1200))
            put("curDeck", JsonPrimitive(1))
            put("curModel", JsonPrimitive((firstModelId ?: 1L).toString()))
            put("dueCounts", JsonPrimitive(true))
            put("estTimes", JsonPrimitive(true))
            put("newBury", JsonPrimitive(true))
            put("newSpread", JsonPrimitive(0))
            put("nextPos", JsonPrimitive(1))
            put("sortBackwards", JsonPrimitive(false))
            put("sortType", JsonPrimitive("noteFld"))
            put("timeLim", JsonPrimitive(0))
            put("lastUnburied", JsonPrimitive(nowMs / 1000L))
        }
        return Json.encodeToString(JsonObject.serializer(), obj)
    }

    private fun tagsText(tags: List<String>): String {
        val clean = tags.map { it.trim() }.filter { it.isNotEmpty() }
        return if (clean.isEmpty()) "" else " " + clean.joinToString(" ") + " "
    }

    private fun plainText(html: String): String {
        val noTags = html.replace(Regex("<[^>]*>"), " ")
        return noTags
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun checksum(text: String): Long {
        if (text.isEmpty()) return 0
        val digest = MessageDigest.getInstance("SHA-1").digest(text.toByteArray(Charsets.UTF_8))
        val hex = digest.take(4).joinToString("") { "%02x".format(it) }
        return hex.toLong(16).toInt().toLong()
    }

    private fun safeMediaName(raw: String): String? {
        val normalized = raw.replace('\\', '/').trim()
        if ('/' in normalized || normalized.isEmpty() || normalized == "." || normalized == "..") return null
        return normalized
    }

    private companion object {
        const val DEFAULT_LATEX_PRE =
            "\\documentclass[12pt]{article}\n\\special{papersize=3in,5in}\n\\usepackage[utf8]{inputenc}\n" +
                "\\usepackage{amssymb,amsmath}\n\\pagestyle{empty}\n\\setlength{\\parindent}{0in}\n\\begin{document}\n"

        const val DEFAULT_DCONF =
            "{\"1\":{\"autoplay\":true,\"id\":1,\"lapse\":{\"delays\":[10],\"leechAction\":0,\"leechFails\":8,\"minInt\":1,\"mult\":0}," +
                "\"maxTaken\":60,\"mod\":0,\"name\":\"Default\",\"new\":{\"bury\":true,\"delays\":[1,10],\"initialFactor\":2500," +
                "\"ints\":[1,4,7],\"order\":1,\"perDay\":20,\"separate\":true},\"replayq\":true," +
                "\"rev\":{\"bury\":true,\"ease4\":1.3,\"fuzz\":0.05,\"ivlFct\":1,\"maxIvl\":36500,\"minSpace\":1,\"perDay\":100}," +
                "\"timer\":0,\"usn\":0}}"

        val SCHEMA = listOf(
            "CREATE TABLE col (id integer primary key, crt integer not null, mod integer not null, scm integer not null, ver integer not null, dty integer not null, usn integer not null, ls integer not null, conf text not null, models text not null, decks text not null, dconf text not null, tags text not null)",
            "CREATE TABLE notes (id integer primary key, guid text not null, mid integer not null, mod integer not null, usn integer not null, tags text not null, flds text not null, sfld integer not null, csum integer not null, flags integer not null, data text not null)",
            "CREATE TABLE cards (id integer primary key, nid integer not null, did integer not null, ord integer not null, mod integer not null, usn integer not null, type integer not null, queue integer not null, due integer not null, ivl integer not null, factor integer not null, reps integer not null, lapses integer not null, left integer not null, odue integer not null, odid integer not null, flags integer not null, data text not null)",
            "CREATE TABLE revlog (id integer primary key, cid integer not null, usn integer not null, ease integer not null, ivl integer not null, lastIvl integer not null, factor integer not null, time integer not null, type integer not null)",
            "CREATE TABLE graves (usn integer not null, oid integer not null, type integer not null)",
            "CREATE INDEX ix_notes_usn ON notes (usn)",
            "CREATE INDEX ix_cards_usn ON cards (usn)",
            "CREATE INDEX ix_revlog_usn ON revlog (usn)",
            "CREATE INDEX ix_cards_nid ON cards (nid)",
            "CREATE INDEX ix_cards_sched ON cards (did, queue, due)",
            "CREATE INDEX ix_revlog_cid ON revlog (cid)",
            "CREATE INDEX ix_notes_csum ON notes (csum)",
        )
    }
}
