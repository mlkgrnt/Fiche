package app.fiche.data

import app.fiche.apkg.SqlDriver
import java.io.File
import java.util.zip.ZipFile
import org.json.JSONObject

/** Metadata written next to fiche.db in a Fiche backup zip. */
data class BackupManifest(
    val version: Int,
    val createdAtMs: Long,
    val packages: Int,
    val decks: Int,
    val notes: Int,
    val cards: Int,
    val reviews: Int,
)

data class BackupInspection(
    val schemaVersion: Int,
    val packageCount: Int,
    val deckCount: Int,
    val noteCount: Int,
    val cardCount: Int,
    val reviewCount: Int,
    val mediaCount: Int,
    val manifest: BackupManifest?,
    val sizeBytes: Long,
)

/**
 * Pure JVM helpers for Fiche backup zips (fiche.db + media/<name> + fiche-backup.json).
 * Used by the Android restore flow and by JVM unit tests with a [SqlDriver].
 */
object BackupArchive {
    const val FORMAT = "fiche-backup"
    const val DB_ENTRY = "fiche.db"
    const val MANIFEST_ENTRY = "fiche-backup.json"
    const val MEDIA_PREFIX = "media/"
    const val MAX_DB_BYTES = 1024L * 1024L * 1024L
    const val MAX_MEDIA_FILE_BYTES = 512L * 1024L * 1024L
    private val REQUIRED_TABLES = setOf("decks", "notes", "note_types", "cards", "revlogs", "meta")

    fun inspect(zipFile: File, sql: SqlDriver, maxSchemaVersion: Int = 6): BackupInspection {
        val temp = File.createTempFile("fiche-inspect-", ".db")
        try {
            ZipFile(zipFile).use { zip ->
                val entries = zip.entries().toList()
                val dbEntry = entries.firstOrNull { it.name == DB_ENTRY }
                    ?: throw IllegalArgumentException("Not a Fiche backup: missing fiche.db")
                if (dbEntry.size > MAX_DB_BYTES) throw IllegalArgumentException("Backup database is too large")
                zip.getInputStream(dbEntry).use { input ->
                    temp.outputStream().use { out ->
                        copyLimited(input, out, MAX_DB_BYTES)
                    }
                }
                val manifest = entries.firstOrNull { it.name == MANIFEST_ENTRY }?.let { entry ->
                    val raw = zip.getInputStream(entry).use { it.readBytes().toString(Charsets.UTF_8) }
                    decodeManifest(raw)
                }
                val mediaCount = entries.count { e -> !e.isDirectory && safeMediaName(e.name) != null }
                val sizeBytes = zipFile.length()

                sql.open(temp).use { s ->
                    val tables = s.query("SELECT name FROM sqlite_master WHERE type = 'table'")
                        .mapNotNull { it.firstOrNull() as? String }.toSet()
                    if (!tables.containsAll(REQUIRED_TABLES)) {
                        throw IllegalArgumentException("Not a Fiche backup: database schema is incomplete")
                    }
                    val schemaVersion = (s.query("PRAGMA user_version").firstOrNull()?.firstOrNull() as? Number)?.toInt() ?: 0
                    if (schemaVersion > maxSchemaVersion) {
                        throw IllegalArgumentException("Backup was created by a newer Fiche version (schema " + schemaVersion + ")")
                    }
                    fun count(table: String): Int =
                        (s.query("SELECT COUNT(*) FROM " + table).firstOrNull()?.firstOrNull() as? Number)?.toInt() ?: 0
                    val deckCount = count("decks")
                    val noteCount = count("notes")
                    val cardCount = count("cards")
                    val reviewCount = count("revlogs")
                    val packageCount = s.query(
                        "SELECT DISTINCT d.name FROM decks d JOIN cards c ON c.deck_id = d.id",
                    ).map { row ->
                        val name = row.firstOrNull() as? String ?: ""
                        if (name.contains("::")) name.substringBefore("::") else name
                    }.filter { it.isNotEmpty() }.toSet().size
                    return BackupInspection(
                        schemaVersion = schemaVersion,
                        packageCount = packageCount,
                        deckCount = deckCount,
                        noteCount = noteCount,
                        cardCount = cardCount,
                        reviewCount = reviewCount,
                        mediaCount = mediaCount,
                        manifest = manifest,
                        sizeBytes = sizeBytes,
                    )
                }
            }
        } finally {
            temp.delete()
        }
    }

    fun extractDatabase(zipFile: File, targetDb: File) {
        targetDb.parentFile?.mkdirs()
        ZipFile(zipFile).use { zip ->
            val entry = zip.getEntry(DB_ENTRY) ?: throw IllegalArgumentException("Missing fiche.db in backup")
            zip.getInputStream(entry).use { input ->
                targetDb.outputStream().use { out -> copyLimited(input, out, MAX_DB_BYTES) }
            }
        }
    }

    /** Extracts only flat media/<filename> entries, rejecting traversal and oversized files. */
    fun extractMedia(zipFile: File, targetDir: File): Int {
        targetDir.mkdirs()
        val root = targetDir.canonicalFile
        var count = 0
        ZipFile(zipFile).use { zip ->
            for (entry in zip.entries()) {
                if (entry.isDirectory) continue
                val name = safeMediaName(entry.name) ?: continue
                val target = File(root, name).canonicalFile
                if (target.parentFile != root) continue
                zip.getInputStream(entry).use { input ->
                    target.outputStream().use { out -> copyLimited(input, out, MAX_MEDIA_FILE_BYTES) }
                }
                count++
            }
        }
        return count
    }

    fun encodeManifest(manifest: BackupManifest): String = JSONObject().apply {
        put("format", FORMAT)
        put("version", manifest.version)
        put("createdAtMs", manifest.createdAtMs)
        put("packages", manifest.packages)
        put("decks", manifest.decks)
        put("notes", manifest.notes)
        put("cards", manifest.cards)
        put("reviews", manifest.reviews)
    }.toString()

    fun decodeManifest(raw: String): BackupManifest? = try {
        val o = JSONObject(raw)
        if (o.optString("format") != FORMAT) null else BackupManifest(
            version = o.optInt("version", 1),
            createdAtMs = o.optLong("createdAtMs", 0L),
            packages = o.optInt("packages", 0),
            decks = o.optInt("decks", 0),
            notes = o.optInt("notes", 0),
            cards = o.optInt("cards", 0),
            reviews = o.optInt("reviews", 0),
        )
    } catch (t: Throwable) {
        null
    }

    private fun safeMediaName(entryName: String): String? {
        if (!entryName.startsWith(MEDIA_PREFIX)) return null
        val relative = entryName.substring(MEDIA_PREFIX.length)
        if (relative.isEmpty() || relative == "." || relative == "..") return null
        if ('/' in relative || '\\' in relative || '\u0000' in relative) return null
        return relative
    }

    private fun copyLimited(input: java.io.InputStream, output: java.io.OutputStream, limit: Long) {
        val buffer = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            total += n
            if (total > limit) throw IllegalArgumentException("Backup entry exceeds size limit")
            output.write(buffer, 0, n)
        }
    }
}
