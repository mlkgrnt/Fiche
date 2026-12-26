package app.fiche.data

import app.fiche.apkg.JdbcSqlDriver
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupArchiveTest {

    private fun createDb(file: File) {
        JdbcSqlDriver().open(file).use { s ->
            s.exec("PRAGMA user_version = 6")
            s.exec("CREATE TABLE decks (id INTEGER PRIMARY KEY, name TEXT NOT NULL)")
            s.exec("CREATE TABLE notes (id INTEGER PRIMARY KEY)")
            s.exec("CREATE TABLE note_types (id INTEGER PRIMARY KEY)")
            s.exec("CREATE TABLE cards (id INTEGER PRIMARY KEY, deck_id INTEGER NOT NULL)")
            s.exec("CREATE TABLE revlogs (id INTEGER PRIMARY KEY)")
            s.exec("CREATE TABLE meta (key TEXT PRIMARY KEY, value TEXT NOT NULL)")
            s.exec("INSERT INTO decks (id, name) VALUES (1, 'Pkg::A'), (2, 'Pkg::B'), (3, 'Other')")
            s.exec("INSERT INTO notes (id) VALUES (1), (2)")
            s.exec("INSERT INTO cards (id, deck_id) VALUES (10, 1), (11, 2), (12, 3)")
            s.exec("INSERT INTO revlogs (id) VALUES (100), (101), (102), (103)")
        }
    }

    private fun zipOf(root: File, db: File, manifest: String, extraEntries: Map<String, ByteArray> = emptyMap()): File {
        val zipFile = File(root, "backup.zip")
        ZipOutputStream(zipFile.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry(BackupArchive.DB_ENTRY))
            db.inputStream().use { it.copyTo(zip) }
            zip.closeEntry()
            zip.putNextEntry(ZipEntry(BackupArchive.MANIFEST_ENTRY))
            zip.write(manifest.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            for ((name, bytes) in extraEntries) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        return zipFile
    }

    @Test
    fun manifestAndBackupInspectionReportCountsAndSchema() {
        val root = kotlin.io.path.createTempDirectory("fiche-backup-test").toFile()
        try {
            val db = File(root, "source.db").also { createDb(it) }
            val manifest = BackupManifest(1, 1_800_000_000_000L, 2, 3, 2, 3, 4)
            val rawManifest = BackupArchive.encodeManifest(manifest)
            assertEquals(manifest, BackupArchive.decodeManifest(rawManifest))
            assertNull(BackupArchive.decodeManifest("{}"))

            val zip = zipOf(
                root, db, rawManifest,
                extraEntries = mapOf(
                    "media/pic.png" to byteArrayOf(1, 2, 3),
                    "media/../evil.txt" to "bad".toByteArray(),
                    "media/sub/nested.txt" to "bad".toByteArray(),
                ),
            )
            val inspection = BackupArchive.inspect(zip, JdbcSqlDriver())
            assertEquals(6, inspection.schemaVersion)
            assertEquals(2, inspection.packageCount)
            assertEquals(3, inspection.deckCount)
            assertEquals(2, inspection.noteCount)
            assertEquals(3, inspection.cardCount)
            assertEquals(4, inspection.reviewCount)
            assertEquals(1, inspection.mediaCount)
            assertEquals(manifest, inspection.manifest)

            val mediaOut = File(root, "out-media")
            assertEquals(1, BackupArchive.extractMedia(zip, mediaOut))
            assertEquals(listOf("pic.png"), mediaOut.list()!!.toList())
            assertFalse(File(root, "evil.txt").exists())
            assertFalse(File(mediaOut, "nested.txt").exists())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun invalidOrNewerBackupsAreRejected() {
        val root = kotlin.io.path.createTempDirectory("fiche-backup-invalid").toFile()
        try {
            val emptyZip = File(root, "empty.zip")
            ZipOutputStream(emptyZip.outputStream()).use { zip ->
                zip.putNextEntry(ZipEntry("readme.txt"))
                zip.write("not a backup".toByteArray())
                zip.closeEntry()
            }
            val missing = runCatching { BackupArchive.inspect(emptyZip, JdbcSqlDriver()) }.exceptionOrNull()
            assertNotNull(missing)
            assertTrue(missing!!.message!!.contains("fiche.db"))

            val db = File(root, "source.db").also { createDb(it) }
            val zip = zipOf(root, db, BackupArchive.encodeManifest(BackupManifest(1, 0, 0, 0, 0, 0, 0)))
            val newer = runCatching { BackupArchive.inspect(zip, JdbcSqlDriver(), maxSchemaVersion = 5) }.exceptionOrNull()
            assertNotNull(newer)
            assertTrue(newer!!.message!!.contains("newer"))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun incompleteDatabaseIsRejected() {
        val root = kotlin.io.path.createTempDirectory("fiche-backup-bad-db").toFile()
        try {
            val db = File(root, "bad.db")
            JdbcSqlDriver().open(db).use { s ->
                s.exec("CREATE TABLE decks (id INTEGER PRIMARY KEY)")
            }
            val zip = zipOf(root, db, "")
            val error = runCatching { BackupArchive.inspect(zip, JdbcSqlDriver()) }.exceptionOrNull()
            assertNotNull(error)
            assertTrue(error!!.message!!.contains("incomplete"))
        } finally {
            root.deleteRecursively()
        }
    }
}