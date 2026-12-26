package app.fiche.apkg

import java.io.File

/** The parsed contents of one `.apkg` package. Close it when the media archive is no longer needed. */
class ApkgPackage internal constructor(
    /** Version from the zip `meta` entry (1 = no entry, 2 = legacy, 3 = modern zstd package). */
    val metaVersion: Int,
    /** `col.ver` of the collection database (11 = legacy JSON blobs, 18 = normalized tables). */
    val schemaVersion: Int,
    val noteTypes: List<NoteType>,
    val decks: List<Deck>,
    val notes: List<Note>,
    val cards: List<Card>,
    val revlogs: List<Revlog>,
    /** Anki collection creation timestamp in epoch seconds; review-card `due` values are day offsets from this day. */
    val crt: Long,
    val media: List<MediaEntry>,
    private val archive: ApkgArchive,
) : AutoCloseable {

    /** Extracts every mapped media file into [outDir]. Returns the number of files written. */
    fun extractMedia(outDir: File): Int {
        outDir.mkdirs()
        val root = outDir.canonicalFile
        var written = 0
        for (entry in media) {
            val entryName = entry.entryName ?: continue
            val target = File(root, entry.name).canonicalFile
            // Never write outside the media folder, whatever name the package declares.
            if (target.parentFile != root && !target.path.startsWith(root.path + File.separator)) continue
            if (target == root) continue
            target.parentFile?.mkdirs()
            archive.openMedia(entryName).use { input ->
                target.outputStream().buffered().use { output -> input.copyTo(output) }
            }
            written++
        }
        return written
    }

    override fun close() {
        archive.close()
    }
}

enum class NoteTypeKind { STANDARD, CLOZE }

data class NoteType(
    val id: Long,
    val name: String,
    val kind: NoteTypeKind,
    val fields: List<String>,
    val templates: List<Template>,
    val css: String,
)

data class Template(
    val ord: Int,
    val name: String,
    val qfmt: String,
    val afmt: String,
)

data class Deck(
    val id: Long,
    val name: String,
    val isDynamic: Boolean = false,
) {
    /** "A::B::C" -> "A::B", or null for top-level decks. */
    val parentName: String?
        get() = name.substringBeforeLast("::", missingDelimiterValue = "").ifEmpty { null }
}

data class Note(
    val id: Long,
    val guid: String,
    val noteTypeId: Long,
    val tags: List<String>,
    val fields: List<String>,
)

data class Card(
    val id: Long,
    val noteId: Long,
    val deckId: Long,
    val ord: Int,
    val type: Int,
    val queue: Int,
    val due: Long,
    val interval: Int,
    val easeFactor: Int,
    val reps: Int,
    val lapses: Int,
    val originalDue: Long,
    val originalDeckId: Long,
    val flags: Int,
    /** Raw `cards.data` JSON (Anki stores FSRS memory state here under `s` / `d`). */
    val data: String = "",
)

data class Revlog(
    val id: Long,
    val cardId: Long,
    val ease: Int,
    val interval: Int,
    val lastInterval: Int,
    val factor: Int,
    val timeMs: Int,
    val type: Int,
)

data class MediaEntry(
    val name: String,
    val entryName: String?,
    val size: Long,
    val sha1: String?,
)
