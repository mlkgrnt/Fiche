package app.fiche.apkg

import java.io.File

/** One Anki-compatible note type to export as a legacy (schema 11) model. */
data class ExportNoteType(
    val id: Long,
    val name: String,
    val isCloze: Boolean,
    val fields: List<String>,
    val templates: List<ExportTemplate>,
    val css: String = ".card { font-family: arial; font-size: 20px; text-align: center; color: #222; background: #fff; }",
)

data class ExportTemplate(
    val name: String,
    val qfmt: String,
    val afmt: String,
)

data class ExportDeck(val id: Long, val name: String)

data class ExportNote(
    val id: Long,
    val guid: String,
    val noteTypeId: Long,
    val fields: List<String>,
    val tags: List<String> = emptyList(),
    val modifiedSec: Long? = null,
)

/**
 * Card scheduling fields use Anki's legacy schema-11 conventions:
 * - new cards: type=0, queue=0, due is the new-card position;
 * - learning/relearning: type 1/3, queue 1, due in epoch seconds;
 * - review: type 2, queue 2, due as a day offset from the collection creation day;
 * - suspended: queue = -1.
 */
data class ExportCard(
    val id: Long,
    val noteId: Long,
    val deckId: Long,
    val ord: Int = 0,
    val type: Int,
    val queue: Int,
    val due: Long,
    val interval: Int = 0,
    val easeFactor: Int = 0,
    val reps: Int = 0,
    val lapses: Int = 0,
    val left: Int = 0,
    val originalDue: Long = 0,
    val originalDeckId: Long = 0,
    val flags: Int = 0,
    val dataJson: String = "",
)

data class ExportRevlog(
    val id: Long,
    val cardId: Long,
    val ease: Int,
    val interval: Int,
    val lastInterval: Int,
    val factor: Int,
    val timeMs: Int,
    val type: Int,
)

data class ExportMediaFile(val name: String, val file: File)

data class ExportPackage(
    /** Collection creation timestamp (epoch seconds, aligned to the local start of day). */
    val crtSec: Long,
    val nowMs: Long,
    val noteTypes: List<ExportNoteType>,
    val decks: List<ExportDeck>,
    val notes: List<ExportNote>,
    val cards: List<ExportCard>,
    val revlogs: List<ExportRevlog> = emptyList(),
    /** Optional extension JSON stored as fiche_progress.json (ignored by Anki). */
    val ficheExtensionJson: String? = null,
)

data class ExportStats(
    val noteTypes: Int,
    val decks: Int,
    val notes: Int,
    val cards: Int,
    val revlogs: Int,
    val media: Int,
)
