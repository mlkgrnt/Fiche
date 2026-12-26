package app.fiche.data

import android.content.Context
import android.net.Uri
import java.io.File

/** A backup zip copied into cache and validated before the user confirms a destructive restore. */
data class PreparedBackup(val zipFile: File, val inspection: BackupInspection)

/**
 * Restores a Fiche backup zip (database + media) atomically with rollback: both the current DB
 * and media are copied aside first, and on any failure the previous state is put back.
 */
class BackupManager(
    private val context: Context,
    private val helper: FicheDb,
    private val mediaDir: File,
) {
    fun prepareFromUri(uri: Uri): PreparedBackup {
        val dir = File(context.cacheDir, "restore-incoming").apply { mkdirs() }
        val zipFile = File(dir, "backup-" + System.currentTimeMillis() + ".zip")
        val input = context.contentResolver.openInputStream(uri) ?: error("Cannot read backup file")
        input.use { src -> zipFile.outputStream().use { src.copyTo(it) } }
        val inspection = runCatching { BackupArchive.inspect(zipFile, AndroidSqlDriver(), FicheDb.VERSION) }
            .onFailure { zipFile.delete() }
            .getOrThrow()
        return PreparedBackup(zipFile, inspection)
    }

    fun restore(prepared: PreparedBackup): BackupInspection {
        val stage = File(context.cacheDir, "restore-stage-" + System.nanoTime()).apply { mkdirs() }
        val rollback = File(context.cacheDir, "restore-rollback-" + System.nanoTime()).apply { mkdirs() }
        val dbPath = context.getDatabasePath(FicheDb.NAME)
        val stageDb = File(stage, BackupArchive.DB_ENTRY)
        val stageMedia = File(stage, "media")
        try {
            BackupArchive.extractDatabase(prepared.zipFile, stageDb)
            BackupArchive.extractMedia(prepared.zipFile, stageMedia)
            helper.close()
            dbPath.parentFile?.mkdirs()
            val rollbackDb = File(rollback, "fiche.db")
            if (dbPath.isFile) dbPath.copyTo(rollbackDb, overwrite = true)
            val rollbackMedia = File(rollback, "media").apply { mkdirs() }
            mediaDir.listFiles()?.filter { it.isFile }?.forEach { file ->
                file.copyTo(File(rollbackMedia, file.name), overwrite = true)
            }
            try {
                deleteAux(dbPath)
                stageDb.copyTo(dbPath, overwrite = true)
                mediaDir.mkdirs()
                mediaDir.listFiles()?.forEach { it.delete() }
                stageMedia.listFiles()?.filter { it.isFile }?.forEach { file ->
                    file.copyTo(File(mediaDir, file.name), overwrite = true)
                }
                // Reopening runs SQLiteOpenHelper.onUpgrade when restoring an older schema backup.
                helper.writableDatabase
            } catch (t: Throwable) {
                runCatching { helper.close() }
                deleteAux(dbPath)
                if (rollbackDb.isFile) rollbackDb.copyTo(dbPath, overwrite = true)
                mediaDir.listFiles()?.forEach { it.delete() }
                rollbackMedia.listFiles()?.forEach { file ->
                    file.copyTo(File(mediaDir, file.name), overwrite = true)
                }
                runCatching { helper.writableDatabase }
                throw t
            }
            return prepared.inspection
        } finally {
            stage.deleteRecursively()
            rollback.deleteRecursively()
        }
    }

    private fun deleteAux(db: File) {
        for (suffix in listOf("-wal", "-shm", "-journal")) File(db.path + suffix).delete()
    }
}
