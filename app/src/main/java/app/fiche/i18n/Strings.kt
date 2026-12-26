package app.fiche.i18n

import androidx.compose.runtime.staticCompositionLocalOf
import app.fiche.data.StudyOrder
import app.fiche.render.CardDirection
import app.fiche.render.CardLayout
import app.fiche.render.FieldRole
import app.fiche.srs.Rating
import app.fiche.update.UpdateTexts

/** App languages, in the order shown in the language picker. */
enum class AppLanguage(val tag: String, val nativeName: String) {
    ZH("zh", "简体中文"),
    EN("en", "English"),
    FR("fr", "Français"),
    RU("ru", "Русский"),
    ES("es", "Español");

    companion object {
        /** Null when [tag] is blank or unknown (meaning: follow the system). */
        fun fromTag(tag: String?): AppLanguage? =
            entries.firstOrNull { it.tag.equals(tag?.trim(), ignoreCase = true) }

        /**
         * Maps a system language code (e.g. "fr-CA") to a supported language. Unknown languages
         * fall back to English.
         */
        fun fromLanguageCode(code: String?): AppLanguage {
            val primary = code?.trim()?.lowercase()?.substringBefore('-')?.substringBefore('_')
            return entries.firstOrNull { it.tag == primary } ?: EN
        }
    }
}

/**
 * Every user-visible string in the app, implemented once per language in `*Strings.kt`.
 * Implemented as a plain Kotlin interface (rather than XML resources) so the compiler enforces
 * that each language defines every entry and dynamic sentences read naturally per language.
 */
interface FicheStrings : UpdateTexts {

    // ------------------------------------------------------------------ common

    val back: String
    val backToDecks: String
    val studyBack: String
    val cancel: String
    val save: String
    val delete: String
    val retry: String
    val settings: String
    val noBrowser: String
    val loadingLabel: String
    val emptyContent: String
    val imageRemoteMissing: String
    val imageMissing: String
    val audioPlay: String
    val audioStop: String
    fun audioMissing(fileName: String): String

    // ------------------------------------------------------------------ navigation / appearance / language

    val navDecks: String
    val navStats: String
    val navSettings: String

    val themeFollowSystem: String
    val themeLight: String
    val themeDark: String

    val accentIndigo: String
    val accentTeal: String
    val accentGreen: String
    val accentAmber: String
    val accentRose: String
    val accentViolet: String
    val accentSky: String

    val languageSection: String
    val languageFollowSystem: String
    val languageHint: String

    // ------------------------------------------------------------------ home

    fun homeSummary(packages: Int, volumes: Int, decks: Int, cards: Int, reviewedToday: Int): String
    fun packageStats(volumes: Int, decks: Int, cards: Int, newCards: Int): String
    fun volumeStats(decks: Int, cards: Int, newCards: Int): String
    fun deckStats(cards: Int, newCards: Int): String
    val badgeNewestDue: String
    val dueLabel: String
    val clearedLabel: String
    val cardLibrary: String
    val emptyDecksTitle: String
    val emptyDecksBody: String
    val pickApkg: String
    val importApkg: String
    val swipeReset: String
    val swipeMastered: String
    val masteredDialogTitle: String
    val resetDialogTitle: String
    fun masteredDialogBody(name: String, total: Int): String
    fun resetDialogBody(name: String, total: Int): String
    val confirmMastered: String
    val confirmReset: String
    fun homeFooter(version: String): String

    fun renamedNotice(name: String): String
    fun restoredNameNotice(name: String): String
    fun renameFailed(reason: String): String
    fun loadFailed(reason: String): String
    fun markedMastered(count: Int, name: String): String
    fun markedMasteredNone(name: String): String
    fun resetProgress(count: Int, name: String): String
    fun resetDeckFailed(reason: String): String
    fun bulkActionFailed(reason: String): String

    // ------------------------------------------------------------------ browse

    val searchPlaceholder: String
    fun matchCount(count: Int): String
    val noMatchedNotes: String
    val browseEmptyDecks: String
    fun browsePackageHeading(name: String, decks: Int): String
    val deckHasNoNotes: String
    val browseDeckNotesFailed: String
    fun browseDeckStats(cards: Int, notes: Int?, due: Int): String

    // ------------------------------------------------------------------ note detail

    val noteDetailTitle: String
    val noteMissing: String
    val cardDetailReadFailed: String
    fun readOnlyHeader(noteType: String, layout: String): String
    val cardPreviewTitle: String
    fun clozeCardTitle(ord: Int): String
    fun cardOrdTitle(ord: Int): String
    val cardSuspended: String
    val cardNew: String
    val cardLearning: String
    val cardRelearning: String
    fun cardReviewing(stability: String): String
    fun cardReps(reps: Int): String
    val faceFront: String
    val faceBack: String
    val noMoreOnThisSide: String
    val noteDetailFooter: String

    // ------------------------------------------------------------------ study

    val preparing: String
    fun remaining(left: Int, total: Int): String
    val cantOpenDeckTitle: String
    val noDueTitle: String
    val noDueBody: String
    val finishedTitle: String
    fun finishedBody(reviewed: Int): String
    val showAnswer: String
    val cardLoadFailed: String
    fun saveReviewFailed(reason: String): String
    val again: String
    val hard: String
    val good: String
    val easy: String
    fun ratingLabel(rating: Rating): String
    fun interval(intervalMs: Long): String

    // ------------------------------------------------------------------ import

    val copyingFile: String
    fun parsingFile(name: String): String
    val parsingSubtitle: String
    val committing: String
    val committingSubtitle: String
    val importFailed: String
    val importPreviewTitle: String
    val importPreviewSection: String
    fun importPreviewDecks(names: String): String
    fun importCommitButton(notes: Int, cards: Int): String
    fun importSummary(notes: Int, cards: Int, media: Int, mediaSize: String): String
    fun importPackageFormat(label: String): String
    fun noteTypeStats(fields: Int, notes: Int, cloze: Boolean): String
    val reusedMappingHint: String
    fun customFieldsAutoHint(count: Int): String
    val importDoneTitle: String
    val importDoneBody: String
    val statNotesAdded: String
    val statNotesUpdated: String
    val statCardsAdded: String
    val statCardsSkipped: String
    val statMediaWritten: String
    val statDecksTouched: String
    val importFallbackDeckName: String
    fun packageLabelModern(schema: Int): String
    fun packageLabelLegacy(schema: Int): String
    fun packageLabelThirdParty(schema: Int): String
    val cannotReadFile: String
    val readFileFailed: String
    fun parseFailed(reason: String?): String
    val invalidApkg: String
    val writeDbFailed: String

    // ------------------------------------------------------------------ package settings & field mapping

    val packageSettingsTitle: String
    val rename: String
    fun packageScope(displayName: String): String
    fun originalName(name: String): String
    val sectionStudyOrder: String
    val sectionDirection: String
    val sectionFaces: String
    val sectionDanger: String
    val orderSequentialHint: String
    val orderShuffledHint: String
    val directionHint: String
    val customFieldsTitle: String
    val customFieldsOnHint: String
    val customFieldsOffHint: String
    val noMappingHint: String
    val noteTypeLabel: String
    fun layoutHeaderName(noteType: String, notes: Int): String
    fun layoutHeaderFields(fields: Int, notes: Int): String
    val faceFrontTitle: String
    val faceBackTitle: String
    val builtInFieldsLabel: String
    val customFieldsLabel: String
    val noBuiltInFields: String
    val noCustomFields: String
    val addCustomField: String
    val deletedFieldsLabel: String
    val deletedFieldsHint: String
    val fieldsTip: String
    val deletePackageTitle: String
    fun deletePackageBody(displayName: String): String
    val deletePackageButton: String
    val renamePackageTitle: String
    val packageNameLabel: String
    fun renameHint(originalName: String): String
    val restoreOriginalName: String
    val deletePackageConfirmTitle: String
    fun deletePackageConfirmBody(displayName: String, decks: Int, cards: Int): String
    val showOnFace: String
    val hideFromFace: String
    val editFieldMappingLabel: String
    val restoreField: String
    val editField: String
    fun originalField(rawName: String): String
    val mapTo: String
    val customFieldOption: String
    val displayNameLabel: String
    val displayNameSupport: String
    fun roleOccupiedSwap(role: String, raw: String): String
    fun roleOccupiedDisplace(role: String, raw: String): String
    val fieldDialogFooter: String
    val deleteMapping: String
    val addCustomTitle: String
    fun addCustomSubtitle(typeName: String, fields: Int): String
    val addCustomBody: String
    val customFieldNameLabel: String
    val add: String
    fun currentBuiltIn(role: String): String
    fun currentCustom(label: String): String
    val currentUnused: String
    val facesNeedOneField: String
    fun saveSettingsFailed(reason: String): String
    val settingsLoadFailed: String
    val cannotWriteLocation: String
    fun mappingApplied(count: Int): String
    fun applyMappingFailed(reason: String): String
    fun packageDeleted(name: String): String
    fun deletePackageFailed(reason: String): String
    fun layoutLabel(layout: CardLayout): String
    fun layoutHint(layout: CardLayout): String
    fun roleLabel(role: FieldRole): String
    fun roleHint(role: FieldRole): String
    fun directionLabel(direction: CardDirection): String
    fun orderLabel(order: StudyOrder): String

    // ------------------------------------------------------------------ settings

    val settingsTitle: String
    val sectionAppearance: String
    val lightAccentTitle: String
    val darkAccentTitle: String
    val accentHint: String
    val sectionFont: String
    val customFontTitle: String
    fun currentFont(name: String): String
    val currentFontSystem: String
    val appliedBoth: String
    val appliedUiOnly: String
    val appliedCardsOnly: String
    val appliedNone: String
    val fontScopeUi: String
    val fontScopeUiSub: String
    val fontScopeCards: String
    val fontScopeCardsSub: String
    val importFontFile: String
    val changeFont: String
    val restoreDefaultFont: String
    val fontHint: String
    val sectionIntervals: String
    val customIntervalsTitle: String
    val intervalsEnabledHint: String
    val intervalsDisabledHint: String
    val intervalsFooter: String
    val unitMinute: String
    val unitHour: String
    val unitDay: String
    val sectionLocalData: String
    val labelPackages: String
    val labelVolumes: String
    val labelDecks: String
    val labelNotes: String
    val labelCards: String
    val labelReviewedToday: String
    val labelTotalReviews: String
    val sectionBackup: String
    val backupBody: String
    val exportBackupButton: String
    val packagingBackup: String
    fun backupExported(files: Int): String
    fun exportFailed(reason: String): String
    val sectionAbout: String
    val aboutBody: String
    fun githubLine(url: String): String
    val downloadAndUpdates: String
    val giveStar: String
    val starCaption: String
    val licenseLine: String
    val sectionDangerOperations: String
    val wipeTitle: String
    val wipeBody: String
    val wipeButton: String
    val wipeConfirmTitle: String
    val wipeConfirmBody: String
    val wipeConfirm: String
    fun wipeFailed(reason: String): String
    val fontFallbackOnStart: String
    val defaultFontName: String
    fun appliedFontNotice(name: String): String
    fun fontUnusableNotice(reason: String): String
    val fontRestored: String
    val fontTooLarge: String
    val fontUnparsable: String
    fun statsLoadFailed(reason: String): String

    // ------------------------------------------------------------------ statistics

    val statsTitle: String
    val statsLoadErrorTitle: String
    val sectionToday: String
    val sectionForecast: String
    val sectionHistory: String
    val statNew: String
    val statReview: String
    val statStreak: String
    val unitWords: String
    val unitDays: String
    fun todayDetail(reps: Int, dueNow: Int, newAvailable: Int): String
    fun totalDetail(learned: Int, reviews: Int): String
    fun forecastTitle(days: Int): String
    fun forecastTotal(count: Int): String
    fun daysChip(days: Int): String
    val todayLabel: String
    fun daysAfter(days: Int): String
    fun daysAgo(days: Int): String
    fun forecastFootnote(newAvailable: Int): String
    fun historyTitle(days: Int): String
    fun historyTotals(newLearned: Int, reviewed: Int): String
    val historyEmpty: String
    val legendNew: String
    val legendReview: String
    fun historyPeak(peak: Int): String
    val statsFootnote: String

    // ------------------------------------------------------------------ updates

    val updatesTitle: String
    fun currentVersion(version: String): String
    val androidTagline: String
    val sectionCheckUpdates: String
    val updateCheckTitle: String
    val updateCheckBody: String
    val checkingUpdates: String
    val recheckUpdates: String
    val checkUpdates: String
    fun upToDate(version: String): String
    val mirroredCheckNotice: String
    val sectionInstallInstructions: String
    val installInstructionsBody: String
    val sectionGitHubRepo: String
    val repoBody: String
    val openRepo: String
    val openReleases: String
    fun newVersionTitle(version: String): String
    fun publishedLine(publishedAt: String, current: String): String
    val noApkAsset: String
    val fallbackApkName: String
    fun downloadingPercent(percent: Int): String
    fun downloadedReady(size: String, viaMirror: Boolean): String
    val installUpdate: String
    val redownload: String
    val retryDownloadApk: String
    val downloadApkInApp: String
    val openReleaseFullNotes: String
    val checkUpdatesFailed: String
    val downloadFailed: String
    fun installPermissionSettingsFailed(reason: String): String
    val allowInstallUnknownApps: String
    fun installerLaunchFailed(reason: String): String

    // ------------------------------------------------------------------ v1.1: package switching, choices, Anki transfer & cloud backup

    /** Filter label meaning "all packages" when several packages exist. */
    val allPackages: String
    val choiceHint: String
    val choiceMultipleHint: String
    val choiceSubmit: String
    fun choiceResult(correct: Boolean, answer: String): String
    val statProgressImported: String
    val statReviewsAdded: String
    val ficheProgressBadge: String
    val restoreBackupButton: String
    val exportAnkiButton: String
    val exportAnkiHint: String
    val exportPackageAnkiButton: String
    fun ankiExported(cards: Int, reviews: Int): String
    val restorePreparing: String
    val restoreConfirmTitle: String
    fun restoreConfirmBody(packages: Int, cards: Int, reviews: Int): String
    val restoreConfirm: String
    fun restoreDone(cards: Int, reviews: Int): String
    fun restoreFailed(reason: String): String
    val sectionCloud: String
    val cloudBody: String
    val openAnkiWeb: String
    val openAnkiHub: String
    val importAnkiPackage: String

}

/** Active language strings for Composables; replaced at the root of the composition. */
val LocalStrings = staticCompositionLocalOf<FicheStrings> { ZhStrings }

/** Lookup for a concrete language. */
object AllStrings {
    val byLanguage: Map<AppLanguage, FicheStrings> = mapOf(
        AppLanguage.ZH to ZhStrings,
        AppLanguage.EN to EnStrings,
        AppLanguage.FR to FrStrings,
        AppLanguage.RU to RuStrings,
        AppLanguage.ES to EsStrings,
    )

    /** Strings for an explicit choice, or for the given system language when [choice] is null. */
    fun forChoice(choice: AppLanguage?, languageCode: String?): FicheStrings =
        byLanguage[choice ?: AppLanguage.fromLanguageCode(languageCode)] ?: EnStrings

    fun forLanguage(language: AppLanguage): FicheStrings = byLanguage.getValue(language)
}
