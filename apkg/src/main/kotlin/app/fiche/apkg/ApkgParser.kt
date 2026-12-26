package app.fiche.apkg

import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

/**
 * Parses an `.apkg` into a [ApkgPackage].
 *
 * @param workDir scratch directory used to materialize the decompressed collection database.
 */
class ApkgParser(private val sql: SqlDriver) {

    fun parse(file: File, workDir: File): ApkgPackage {
        workDir.mkdirs()
        val archive = ApkgArchive(file)
        try {
            val dbFile = File(workDir, "collection.sqlite")
            archive.extractCollection(dbFile)
            stripUnicaseCollation(dbFile)

            sql.open(dbFile).use { session ->
                val ver = (session.query("SELECT ver FROM col").firstOrNull()?.get(0) as? Number)?.toInt() ?: 11
                val noteTypes: List<NoteType>
                val decks: List<Deck>
                if (ver >= 18) {
                    noteTypes = readModernNoteTypes(session)
                    decks = readModernDecks(session)
                } else {
                    val row = session.query("SELECT models, decks FROM col").first()
                    noteTypes = parseLegacyModels(row[0] as? String ?: "")
                    decks = parseLegacyDecks(row[1] as? String ?: "")
                }
                val notes = readNotes(session)
                val cards = readCards(session)
                val crt = (session.query("SELECT crt FROM col").firstOrNull()?.get(0) as? Number)?.toLong() ?: 0L
                val revlogs = readRevlogs(session)
                return ApkgPackage(
                    metaVersion = archive.metaVersion,
                    schemaVersion = ver,
                    noteTypes = noteTypes.sortedBy { it.id },
                    decks = decks.sortedBy { it.name },
                    notes = notes,
                    cards = cards,
                    revlogs = revlogs,
                    crt = crt,
                    media = archive.listMedia().sortedBy { it.name },
                    archive = archive,
                )
            }
        } catch (t: Throwable) {
            archive.close()
            throw t
        }
    }

    /**
     * Schema 18 tables declare `COLLATE unicase` on name columns. That collation only exists inside
     * Anki's bundled SQLite, so every other engine (Android's framework SQLite, sqlite-jdbc) refuses
     * to plan queries against those tables. We work on a throwaway copy, so rewrite the table DDL
     * in `sqlite_master` to use the default collation and bump the schema version.
     */
    private fun stripUnicaseCollation(dbFile: File) {
        sql.open(dbFile).use { s ->
            val hasModernTables = s.query(
                "SELECT name FROM sqlite_master WHERE type='table' AND name='notetypes'"
            ).isNotEmpty()
            if (!hasModernTables) return
            val version = (s.query("PRAGMA schema_version").firstOrNull()?.get(0) as? Number)?.toInt() ?: 0
            s.exec("PRAGMA writable_schema=ON")
            s.exec(
                "UPDATE sqlite_master SET sql = replace(sql, 'COLLATE unicase', '') " +
                    "WHERE type = 'table' AND sql LIKE '%COLLATE unicase%'"
            )
            s.exec("PRAGMA writable_schema=OFF")
            s.exec("PRAGMA schema_version = ${version + 1}")
        }
    }

    // ---------------------------------------------------------------- schema 18 (normalized tables)

    private fun readModernNoteTypes(s: SqlSession): List<NoteType> {
        val fieldsByType = s.query("SELECT ntid, ord, name FROM fields")
            .groupBy({ (it[0] as Number).toLong() }, { NoteFieldRow((it[1] as Number).toInt(), it[2] as String) })
        val templatesByType = s.query("SELECT ntid, ord, name, config FROM templates")
            .groupBy({ (it[0] as Number).toLong() }, { row ->
                val config = row[3] as? ByteArray ?: ByteArray(0)
                val (qfmt, afmt) = decodeTemplateConfig(config)
                Template(
                    ord = (row[1] as Number).toInt(),
                    name = row[2] as String,
                    qfmt = qfmt,
                    afmt = afmt,
                )
            })
        return s.query("SELECT id, name, config FROM notetypes").map { row ->
            val id = (row[0] as Number).toLong()
            val config = row[2] as? ByteArray ?: ByteArray(0)
            NoteType(
                id = id,
                name = row[1] as String,
                kind = if (ProtoReader.varintField(config, 1, 0) == 1) NoteTypeKind.CLOZE else NoteTypeKind.STANDARD,
                fields = fieldsByType[id].orEmpty().sortedBy { it.ord }.map { it.name },
                templates = templatesByType[id].orEmpty().sortedBy { it.ord },
                css = ProtoReader.stringField(config, 3) ?: "",
            )
        }
    }

    private fun readModernDecks(s: SqlSession): List<Deck> =
        s.query("SELECT id, name FROM decks").map { row ->
            Deck(id = (row[0] as Number).toLong(), name = normalizeDeckName(row[1] as String))
        }

    private data class NoteFieldRow(val ord: Int, val name: String)

    /** Template config: field 1 = question format, field 2 = answer format (both plain strings). */
    private fun decodeTemplateConfig(config: ByteArray): Pair<String, String> {
        var qfmt = ""
        var afmt = ""
        val r = ProtoReader.of(config)
        while (r.hasMore()) {
            val tag = r.readTag()
            when {
                tag.field == 1 && tag.wire == 2 -> qfmt = r.readString()
                tag.field == 2 && tag.wire == 2 -> afmt = r.readString()
                else -> r.skip(tag.wire)
            }
        }
        return qfmt to afmt
    }

    // ---------------------------------------------------------------- schema 11 (JSON blobs in `col`)

    private fun parseLegacyModels(json: String): List<NoteType> {
        if (json.isBlank()) return emptyList()
        val root = Json.parseToJsonElement(json).jsonObject
        return root.values.mapNotNull { element ->
            val m = element as? JsonObject ?: return@mapNotNull null
            val id = m.long("id") ?: return@mapNotNull null
            val fields = (m["flds"] as? JsonArray).orEmpty().mapNotNull { f ->
                ((f as? JsonObject)?.get("name") as? JsonPrimitive)?.contentOrNull
            }
            val templates = (m["tmpls"] as? JsonArray).orEmpty().mapIndexedNotNull { index, t ->
                val to = t as? JsonObject ?: return@mapIndexedNotNull null
                Template(
                    ord = to.int("ord") ?: index,
                    name = to.string("name") ?: "Card ${index + 1}",
                    qfmt = to.string("qfmt") ?: "",
                    afmt = to.string("afmt") ?: "",
                )
            }
            NoteType(
                id = id,
                name = m.string("name") ?: "Note type $id",
                kind = if ((m.int("type") ?: 0) == 1) NoteTypeKind.CLOZE else NoteTypeKind.STANDARD,
                fields = fields,
                templates = templates,
                css = m.string("css") ?: "",
            )
        }
    }

    private fun parseLegacyDecks(json: String): List<Deck> {
        if (json.isBlank()) return emptyList()
        val root = Json.parseToJsonElement(json).jsonObject
        return root.values.mapNotNull { element ->
            val d = element as? JsonObject ?: return@mapNotNull null
            val id = d.long("id") ?: return@mapNotNull null
            Deck(
                id = id,
                name = normalizeDeckName(d.string("name") ?: "Deck $id"),
                isDynamic = (d.int("dyn") ?: 0) != 0,
            )
        }
    }

    // ---------------------------------------------------------------- notes / cards (same in both)

    private fun readNotes(s: SqlSession): List<Note> =
        s.query("SELECT id, guid, mid, tags, flds FROM notes").map { row ->
            val tags = (row[3] as String).trim()
            Note(
                id = (row[0] as Number).toLong(),
                guid = row[1] as String,
                noteTypeId = (row[2] as Number).toLong(),
                tags = if (tags.isEmpty()) emptyList() else tags.split(Regex("\\s+")),
                fields = (row[4] as String).split('\u001f'),
            )
        }

    private fun readCards(s: SqlSession): List<Card> =
        s.query(
            "SELECT id, nid, did, ord, type, queue, due, ivl, factor, reps, lapses, odue, odid, flags, data FROM cards"
        ).map { row ->
            Card(
                id = (row[0] as Number).toLong(),
                noteId = (row[1] as Number).toLong(),
                deckId = (row[2] as Number).toLong(),
                ord = (row[3] as Number).toInt(),
                type = (row[4] as Number).toInt(),
                queue = (row[5] as Number).toInt(),
                due = (row[6] as Number).toLong(),
                interval = (row[7] as Number).toInt(),
                easeFactor = (row[8] as Number).toInt(),
                reps = (row[9] as Number).toInt(),
                lapses = (row[10] as Number).toInt(),
                originalDue = (row[11] as Number).toLong(),
                originalDeckId = (row[12] as Number).toLong(),
                flags = (row[13] as Number).toInt(),
                data = row[14] as? String ?: "",
            )
        }

    private fun readRevlogs(s: SqlSession): List<Revlog> {
        val hasTable = s.query("SELECT name FROM sqlite_master WHERE type='table' AND name='revlog'").isNotEmpty()
        if (!hasTable) return emptyList()
        return s.query("SELECT id, cid, ease, ivl, lastIvl, factor, time, type FROM revlog").map { row ->
            Revlog(
                id = (row[0] as Number).toLong(),
                cardId = (row[1] as Number).toLong(),
                ease = (row[2] as Number).toInt(),
                interval = (row[3] as Number).toInt(),
                lastInterval = (row[4] as Number).toInt(),
                factor = (row[5] as Number).toInt(),
                timeMs = (row[6] as Number).toInt(),
                type = (row[7] as Number).toInt(),
            )
        }
    }

    private companion object {
        fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull
        fun JsonObject.int(key: String): Int? = (this[key] as? JsonPrimitive)?.intOrNull
        fun JsonObject.long(key: String): Long? = (this[key] as? JsonPrimitive)?.contentOrNull?.toLongOrNull()
        fun normalizeDeckName(raw: String): String =
            if ('\u001f' in raw) raw.split('\u001f').joinToString("::") else raw
    }
}
