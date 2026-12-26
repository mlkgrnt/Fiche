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

    /** Path shown inside its package, e.g. "A1::V_01" for "Pkg::A1::V_01"; null for a top-level deck. */
    val pathInPackage: String? get() = if (name.contains("::") && packageName != name) {
        name.removePrefix(packageName).removePrefix("::")
    } else null

    /**
     * First folder below the package — the 卡册 (volume) this deck lives in.
     * "Pkg::A1::V_01" → "A1"; decks directly under the package (or the single deck itself) → null.
     */
    val volumeName: String? get() = pathInPackage?.takeIf { it.contains("::") }?.substringBefore("::")

    /** Stable fold key of the volume, e.g. "Pkg::A1"; null when the deck is not inside a volume. */
    val volumeKey: String? get() = volumeName?.let { "$packageName::$it" }

    /** Path between the volume and the deck leaf, e.g. "Unit 1" in "Pkg::A1::Unit 1::V_01"; null if none. */
    val pathInVolume: String? get() {
        val path = pathInPackage ?: return null
        val rest = path.substringAfter("::", missingDelimiterValue = "")
        if (rest.isEmpty() || rest == path) return null
        return rest.substringBeforeLast("::", missingDelimiterValue = "").ifEmpty { null }
    }
}

/** Decks that live inside one mid-level folder (卡册) of a package, e.g. A1 / A2. */
data class VolumeGroup(
    val packageName: String,
    val name: String,
    val decks: List<DeckSummary>,
) {
    /** Equals the Anki path of the folder, e.g. "西语速通 ELE A1A2::A1"; also the fold-state key. */
    val key: String get() = "$packageName::$name"
    val total: Int get() = decks.sumOf { it.total }
    val due: Int get() = decks.sumOf { it.due }
    val newCards: Int get() = decks.sumOf { it.newCards }
}

/** All decks that live under one top-level Anki deck (卡包), structured as package → 卡册 → 牌组. */
data class PackageGroup(
    val name: String,
    /** Decks sitting directly under the package (no volume folder in between). */
    val decks: List<DeckSummary>,
    /** Mid-level folders (卡册) below the package, sorted by name. */
    val volumes: List<VolumeGroup> = emptyList(),
) {
    /** Every deck of the package: direct decks first, then the decks of each volume. */
    val allDecks: List<DeckSummary> get() = decks + volumes.flatMap { it.decks }
    val total: Int get() = allDecks.sumOf { it.total }
    val due: Int get() = allDecks.sumOf { it.due }
    val newCards: Int get() = allDecks.sumOf { it.newCards }

    /** A package with a single deck named exactly like the package needs no extra fold step. */
    val isSingleDeck: Boolean get() = decks.size == 1 && volumes.isEmpty() && decks[0].name == name
}

/** Groups decks into package → 卡册 → 牌组, sorted case-insensitively at every level. */
fun groupByPackage(decks: List<DeckSummary>): List<PackageGroup> =
    decks.groupBy { it.packageName }
        .map { (name, list) ->
            val direct = list.filter { it.volumeName == null }.sortedBy { it.name.lowercase() }
            val volumes = list.filter { it.volumeName != null }
                .groupBy { it.volumeName!! }
                .map { (volumeName, volumeDecks) ->
                    VolumeGroup(name, volumeName, volumeDecks.sortedBy { it.name.lowercase() })
                }
                .sortedBy { it.name.lowercase() }
            PackageGroup(name, direct, volumes)
        }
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
                    FieldRole.NOTE, FieldRole.IMAGE,
                )
            } else {
                keys(
                    FieldRole.WORD, FieldRole.PRONUNCIATION, FieldRole.PART_OF_SPEECH, FieldRole.EXAMPLE,
                    FieldRole.COLLOCATION, FieldRole.SYNONYM, FieldRole.ANTONYM, FieldRole.FORM,
                    FieldRole.ETYMOLOGY, FieldRole.NOTE, FieldRole.IMAGE,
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
    /** Cards whose scheduling state was taken from a Fiche extension or Anki export on first import. */
    val progressImported: Int = 0,
    /** Review log rows newly added from the package (deduplicated). */
    val reviewsAdded: Int = 0,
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
    /** True when the package already had a saved mapping for this note type and it is reused. */
    val reusedMapping: Boolean = false,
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
    /** True when the package carries Fiche's own extension entry with exact progress/mappings. */
    val hasFicheProgress: Boolean = false,
)
