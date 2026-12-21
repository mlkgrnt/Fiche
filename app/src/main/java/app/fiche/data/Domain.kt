package app.fiche.data

import app.fiche.render.CardDirection
import app.fiche.render.CardLayout
import app.fiche.render.FieldMapping
import app.fiche.render.FieldRole
import app.fiche.render.NoteContent
import app.fiche.render.RenderOptions
import app.fiche.srs.CardState
import app.fiche.srs.Rating
import app.fiche.srs.ReviewLog
import app.fiche.srs.SrsCard

/** One deck row on the home screen. */
data class DeckSummary(
    val id: Long,
    val name: String,
    val total: Int,
    val due: Int,
    val newCards: Int,
) {
    val depth: Int get() = name.count { it == ':' } / 2
    val leafName: String get() = name.substringAfterLast("::")
    val parentPath: String? get() = name.substringBeforeLast("::", missingDelimiterValue = "").ifEmpty { null }

    /** Top-level Anki deck this deck belongs to; settings and folding are scoped to it. */
    val packageName: String get() = name.substringBefore("::")

    /** Path shown inside its package, e.g. "A::B" for "Pkg::A::B"; null for a top-level deck. */
    val pathInPackage: String? get() = if (name.contains("::") && packageName != name) {
        name.removePrefix(packageName).removePrefix("::")
    } else null
}

/** All decks that live under one top-level Anki deck. */
data class PackageGroup(
    val name: String,
    val decks: List<DeckSummary>,
) {
    val total: Int get() = decks.sumOf { it.total }
    val due: Int get() = decks.sumOf { it.due }
    val newCards: Int get() = decks.sumOf { it.newCards }

    /** A package with a single deck named exactly like the package needs no extra fold step. */
    val isSingleDeck: Boolean get() = decks.size == 1 && decks[0].name == name
}

/** Groups decks by top-level name, sorted case-insensitively. */
fun groupByPackage(decks: List<DeckSummary>): List<PackageGroup> =
    decks.groupBy { it.packageName }
        .map { (name, list) -> PackageGroup(name, list.sortedBy { it.name.lowercase() }) }
        .sortedBy { it.name.lowercase() }

/** Order in which a deck's due cards are presented within one study session. */
enum class StudyOrder(val label: String) {
    SEQUENTIAL("按顺序"),
    SHUFFLED("打乱顺序"),
}

/**
 * Per-package study and display behaviour, stored in [FicheStore] under `package_config:<name>`.
 * Packages are top-level Anki decks (`Pkg` covers `Pkg` and every `Pkg::…` sub-deck).
 *
 * [frontKeys] / [backKeys] hold category keys: built-in role names ([FieldRole.name]) and/or
 * custom field ids ([app.fiche.render.CustomField.id]), so custom fields can be toggled per face.
 */
data class PackageConfig(
    val order: StudyOrder = StudyOrder.SEQUENTIAL,
    val direction: CardDirection = CardDirection.TARGET_TO_MEANING,
    val customFields: Boolean = false,
    val frontKeys: Set<String> = defaultFront(direction),
    val backKeys: Set<String> = defaultBack(direction),
) {
    /** Renderer options derived from this config; custom fields only apply when enabled. */
    fun renderOptions(): RenderOptions = RenderOptions(
        direction = direction,
        frontKeys = if (customFields) frontKeys else null,
        backKeys = if (customFields) backKeys else null,
    )

    companion object {
        private fun keys(vararg roles: FieldRole): Set<String> = roles.mapTo(LinkedHashSet()) { it.name }

        fun defaultFront(direction: CardDirection): Set<String> =
            if (direction == CardDirection.TARGET_TO_MEANING) {
                keys(FieldRole.WORD, FieldRole.PRONUNCIATION, FieldRole.PART_OF_SPEECH)
            } else {
                keys(FieldRole.DEFINITION, FieldRole.TRANSLATION)
            }

        fun defaultBack(direction: CardDirection): Set<String> =
            if (direction == CardDirection.TARGET_TO_MEANING) {
                keys(
                    FieldRole.DEFINITION, FieldRole.TRANSLATION, FieldRole.EXAMPLE, FieldRole.COLLOCATION,
                    FieldRole.SYNONYM, FieldRole.ANTONYM, FieldRole.FORM, FieldRole.ETYMOLOGY,
                    FieldRole.NOTE, FieldRole.EXTRA, FieldRole.IMAGE,
                )
            } else {
                keys(
                    FieldRole.WORD, FieldRole.PRONUNCIATION, FieldRole.PART_OF_SPEECH, FieldRole.EXAMPLE,
                    FieldRole.COLLOCATION, FieldRole.SYNONYM, FieldRole.ANTONYM, FieldRole.FORM,
                    FieldRole.ETYMOLOGY, FieldRole.NOTE, FieldRole.EXTRA, FieldRole.IMAGE,
                )
            }
    }
}

/**
 * Fixed intervals (in seconds) for the four rating buttons, stored globally in `meta`. When
 * [enabled] is false the scheduler uses pure FSRS-6; when true each button schedules its card
 * `now + seconds` while FSRS still updates stability / difficulty.
 */
data class CustomIntervals(
    val enabled: Boolean = false,
    val again: Long = 60L,
    val hard: Long = 360L,
    val good: Long = 600L,
    val easy: Long = 8L * 86_400L,
) {
    fun secondsFor(rating: Rating): Long = when (rating) {
        Rating.AGAIN -> again
        Rating.HARD -> hard
        Rating.GOOD -> good
        Rating.EASY -> easy
    }

    fun withSeconds(rating: Rating, seconds: Long): CustomIntervals {
        val s = seconds.coerceIn(1L, MAX_SECONDS)
        return when (rating) {
            Rating.AGAIN -> copy(again = s)
            Rating.HARD -> copy(hard = s)
            Rating.GOOD -> copy(good = s)
            Rating.EASY -> copy(easy = s)
        }
    }

    /** Null when disabled, so the scheduler falls back to pure FSRS-6. */
    fun asMap(): Map<Rating, Long>? =
        if (!enabled) null else Rating.entries.associateWith { secondsFor(it) }

    companion object {
        const val MAX_SECONDS: Long = 365L * 24 * 3600
    }
}

/** Minimal schedule view of a card, used by bulk deck operations. */
data class CardSchedule(val cardId: Long, val srs: SrsCard, val suspended: Boolean)

/** A note type stored for a package, with the mapping currently applied to its notes. */
data class NoteTypeRecord(
    val id: Long,
    val packageName: String,
    val name: String,
    val isCloze: Boolean,
    val fields: List<String>,
    val mapping: FieldMapping,
    val noteCount: Int,
)

/** A card loaded for study, joined with its note content. */
data class StudyCard(
    val cardId: Long,
    val noteId: Long,
    val deckId: Long,
    val ord: Int,
    val srs: SrsCard,
    val content: NoteContent,
    val tags: List<String>,
    val noteType: String,
)

/** A note row as shown/edited in the browser. */
data class NoteRow(
    val id: Long,
    val noteType: String,
    val layout: CardLayout,
    val content: NoteContent,
    val tags: List<String>,
)

data class CardRecord(
    val id: Long,
    val noteId: Long,
    val deckId: Long,
    val ord: Int,
    val srs: SrsCard,
    val suspended: Boolean,
)

/** Summary shown after a package is committed. */
data class ImportResult(
    val notesAdded: Int,
    val notesUpdated: Int,
    val cardsAdded: Int,
    val cardsSkipped: Int,
    val mediaWritten: Int,
    val decksTouched: Int,
    val noteTypes: Int,
)

/** Per note-type info shown in the import wizard. */
data class NoteTypePreview(
    val id: Long,
    val name: String,
    val isCloze: Boolean,
    val fields: List<String>,
    val mapping: FieldMapping,
    val noteCount: Int,
    val sampleFields: List<String>,
)

/** Parse result of a package before anything is written to the database. */
data class ImportPreview(
    val fileName: String,
    val metaVersion: Int,
    val schemaVersion: Int,
    val noteTypes: List<NoteTypePreview>,
    val deckNames: List<String>,
    val noteCount: Int,
    val cardCount: Int,
    val mediaCount: Int,
    val mediaBytes: Long,
)
