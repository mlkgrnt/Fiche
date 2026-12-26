package app.fiche.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import app.fiche.BuildConfig
import app.fiche.data.AndroidSqlDriver
import app.fiche.data.BackupManager
import app.fiche.data.BackupManifest
import app.fiche.data.BackupArchive
import app.fiche.data.CardRecord
import app.fiche.data.CustomIntervals
import app.fiche.data.DeckSummary
import app.fiche.data.FicheDb
import app.fiche.data.FicheStore
import app.fiche.data.ImportPreview
import app.fiche.data.ImportResult
import app.fiche.data.ImportSession
import app.fiche.data.NoteRow
import app.fiche.data.NoteTypeRecord
import app.fiche.data.PackageConfig
import app.fiche.data.PackageImporter
import app.fiche.data.PackageExporter
import app.fiche.data.PreparedBackup
import app.fiche.data.StudyCard
import app.fiche.data.StudyOrder
import app.fiche.data.StudyStats
import app.fiche.data.StudyStatsCalculator
import app.fiche.data.groupByPackage
import app.fiche.render.CardDirection
import app.fiche.render.FieldMapping
import app.fiche.render.FieldRole
import app.fiche.render.RenderOptions
import app.fiche.srs.FsrsScheduler
import app.fiche.srs.IntervalPreview
import app.fiche.srs.Rating
import app.fiche.i18n.AllStrings
import app.fiche.i18n.AppLanguage
import app.fiche.i18n.FicheStrings
import app.fiche.ui.theme.CustomFontUi
import app.fiche.ui.theme.ThemeAccent
import java.util.Locale
import app.fiche.ui.theme.FontScope
import app.fiche.ui.theme.loadCustomFontFamily
import app.fiche.update.ReleaseInfo
import app.fiche.update.Updater
import java.io.BufferedOutputStream
import java.io.File
import java.time.ZoneId
import java.util.Calendar
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

/** Root destinations of the bottom navigation bar. */
enum class AppTab {
    DECKS,
    STATS,
    SETTINGS,
}

sealed interface Screen {
    data object Home : Screen
    data class Study(val deckId: Long, val deckName: String) : Screen
    data object Import : Screen
    data object Browse : Screen
    data class NoteDetail(val noteId: Long) : Screen
    data object Stats : Screen
    data object Settings : Screen
    data class PackageSettings(val packageName: String) : Screen
    data object Updates : Screen
}

/** Statistics tab state: aggregated review history and the upcoming-review forecast. */
data class StatsUi(
    val loading: Boolean = true,
    val stats: StudyStats? = null,
    val error: String? = null,
    val packages: List<String> = emptyList(),
    val selectedPackage: String? = null,
)

data class HomeUi(
    val loading: Boolean = true,
    val decks: List<DeckSummary> = emptyList(),
    val notes: Int = 0,
    val cards: Int = 0,
    val reviewedToday: Int = 0,
    val totalReviews: Int = 0,
)

data class StudyUi(
    val deckId: Long,
    val deckName: String,
    val loading: Boolean = true,
    val error: String? = null,
    val cards: List<StudyCard> = emptyList(),
    val index: Int = 0,
    val revealed: Boolean = false,
    val previews: List<IntervalPreview> = emptyList(),
    val reviewed: Int = 0,
    val shownAtMs: Long = 0,
    val options: RenderOptions = RenderOptions(),
    val choiceSelection: Set<Int> = emptySet(),
    val choiceCorrect: Boolean? = null,
) {
    val total: Int get() = cards.size
    val current: StudyCard? get() = cards.getOrNull(index)
    val finished: Boolean get() = !loading && error == null && index >= cards.size
}

data class ImportUi(
    val stage: Stage = Stage.IDLE,
    val fileName: String? = null,
    val preview: ImportPreview? = null,
    val mappings: Map<Long, FieldMapping> = emptyMap(),
    val result: ImportResult? = null,
    val error: String? = null,
) {
    enum class Stage { IDLE, COPYING, PARSING, READY, COMMITTING, DONE, ERROR }
}

data class BrowseUi(
    val loading: Boolean = true,
    val query: String = "",
    val decks: List<DeckSummary> = emptyList(),
    val searchResults: List<NoteRow> = emptyList(),
    val expandedDecks: Set<Long> = emptySet(),
    val notesByDeck: Map<Long, List<NoteRow>> = emptyMap(),
    val loadingDecks: Set<Long> = emptySet(),
    val packages: List<String> = emptyList(),
    val selectedPackage: String? = null,
)

/** Read-only preview of one note: its rendered cards and their schedule state. */
data class NoteDetailUi(
    val noteId: Long,
    val loading: Boolean = true,
    val note: NoteRow? = null,
    val cards: List<CardRecord> = emptyList(),
    val options: RenderOptions = RenderOptions(),
    val error: String? = null,
)

data class PackageSettingsUi(
    val packageName: String,
    val loading: Boolean = true,
    val config: PackageConfig = PackageConfig(),
    val noteTypes: List<NoteTypeRecord> = emptyList(),
    val error: String? = null,
)

/** A downloaded update APK ready to be handed to the system package installer. */
data class DownloadedUpdate(
    val version: String,
    val file: File,
    val size: Long,
    val viaMirror: Boolean = false,
)

/** State of the in-app update check / download page. */
data class UpdateUi(
    val checking: Boolean = false,
    val checked: Boolean = false,
    val error: String? = null,
    val release: ReleaseInfo? = null,
    val hasUpdate: Boolean = false,
    val checkViaMirror: Boolean = false,
    val downloading: Boolean = false,
    val progress: Float = 0f,
    val downloadError: String? = null,
    val downloaded: DownloadedUpdate? = null,
)

/** App state holder: screens, study queue, import session, browser. All heavy work runs on IO. */
class FicheController(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val helper = FicheDb(appContext)
    private val store = FicheStore(helper)
    private val importer = PackageImporter(
        store = store,
        workRoot = File(appContext.cacheDir, "apkg-work"),
        mediaDir = File(appContext.filesDir, "media"),
    )
    private val backupManager = BackupManager(appContext, helper, importer.mediaDir)
    private val intervalScheduler: FsrsScheduler
        get() = FsrsScheduler(enableFuzzing = false, desiredRetention = 0.9, customIntervals = customIntervals.asMap())
    private var session: ImportSession? = null
    private val backStack = ArrayList<Screen>()

    val mediaDir: File get() = importer.mediaDir

    var themeMode by mutableStateOf(ThemeMode.SYSTEM)
        private set
    var lightAccent by mutableStateOf(ThemeAccent.INDIGO)
        private set
    var darkAccent by mutableStateOf(ThemeAccent.INDIGO)
        private set
    var language by mutableStateOf<AppLanguage?>(null)
        private set
    var strings by mutableStateOf(AllStrings.forChoice(null, Locale.getDefault().language))
        private set
    var customIntervals by mutableStateOf(CustomIntervals())
        private set
    var customFont by mutableStateOf<CustomFontUi?>(null)
        private set
    var fontScope by mutableStateOf(FontScope())
        private set
    var screen by mutableStateOf<Screen>(Screen.Home)
        private set

    var home by mutableStateOf(HomeUi())
        private set
    var study by mutableStateOf<StudyUi?>(null)
        private set
    var importState by mutableStateOf(ImportUi())
        private set
    var browse by mutableStateOf(BrowseUi())
        private set
    var noteDetail by mutableStateOf<NoteDetailUi?>(null)
        private set
    var packageSettings by mutableStateOf<PackageSettingsUi?>(null)
        private set
    var stats by mutableStateOf(StatsUi())
        private set
    var expandedHomePackages by mutableStateOf<Set<String>>(emptySet())
        private set
    var expandedHomeVolumes by mutableStateOf<Set<String>>(emptySet())
        private set

    /** Custom display names for packages, keyed by canonical top-level deck name. */
    var packageAliases by mutableStateOf<Map<String, String>>(emptyMap())
        private set

    /** Deck the home list should scroll to once after a cold start (newest due card's deck). */
    var homeFocusDeckId by mutableStateOf<Long?>(null)
        private set

    /** Deck marked "最新到期" on the home list after a cold start; cleared once a deck is opened. */
    var homeArrivalDeckId by mutableStateOf<Long?>(null)
        private set
    private var initialFocusPending = true
    var backupMessage by mutableStateOf<String?>(null)
        private set
    var update by mutableStateOf(UpdateUi())
        private set
    var notice by mutableStateOf<String?>(null)
        private set
    /** Validated backup waiting for the user to confirm replacement. */
    var pendingRestore by mutableStateOf<PreparedBackup?>(null)
        private set
    var restoring by mutableStateOf(false)
        private set

    val currentTab: AppTab
        get() = when (screen) {
            Screen.Home -> AppTab.DECKS
            Screen.Stats -> AppTab.STATS
            Screen.Settings -> AppTab.SETTINGS
            else -> AppTab.DECKS
        }
    val isRootTab: Boolean get() = screen == Screen.Home || screen == Screen.Stats || screen == Screen.Settings

    init {
        scope.launch {
            val loaded = loadSettingsState()
            applyLoadedState(loaded)
            if (loaded.fontFallback) notice = strings.fontFallbackOnStart
            refreshHome()
        }
    }

    private suspend fun loadSettingsState(): LoadedState = withContext(Dispatchers.IO) {
        val mode = runCatching { ThemeMode.valueOf(store.getSetting(KEY_THEME) ?: ThemeMode.SYSTEM.name) }
            .getOrDefault(ThemeMode.SYSTEM)
        val expanded = runCatching {
            FicheStore.decodeStringArray(store.getSetting(KEY_HOME_EXPANDED)).toSet()
        }.getOrDefault(emptySet())
        val expandedVolumes = runCatching {
            FicheStore.decodeStringArray(store.getSetting(KEY_HOME_EXPANDED_VOLUMES)).toSet()
        }.getOrDefault(emptySet())
        val aliases = runCatching { store.packageAliases() }.getOrDefault(emptyMap())
        val intervals = FicheStore.decodeCustomIntervals(store.getSetting(KEY_INTERVALS))
        val fontScope = FontScope(
            ui = store.getSetting(KEY_FONT_UI) != "0",
            cards = store.getSetting(KEY_FONT_CARDS) != "0",
        )
        val lightAccent = runCatching {
            ThemeAccent.valueOf(store.getSetting(KEY_LIGHT_ACCENT).orEmpty())
        }.getOrDefault(ThemeAccent.INDIGO)
        val darkAccent = runCatching {
            ThemeAccent.valueOf(store.getSetting(KEY_DARK_ACCENT).orEmpty())
        }.getOrDefault(ThemeAccent.INDIGO)
        val language = AppLanguage.fromTag(store.getSetting(KEY_LANGUAGE))
        val (font, fontFallback) = loadStoredFont()
        LoadedState(mode, lightAccent, darkAccent, language, expanded, expandedVolumes, aliases, intervals, font, fontScope, fontFallback)
    }

    private fun applyLoadedState(loaded: LoadedState) {
        themeMode = loaded.mode
        lightAccent = loaded.lightAccent
        darkAccent = loaded.darkAccent
        language = loaded.language
        strings = AllStrings.forChoice(loaded.language, Locale.getDefault().language)
        Updater.texts = strings
        expandedHomePackages = loaded.expanded
        expandedHomeVolumes = loaded.expandedVolumes
        packageAliases = loaded.aliases
        customIntervals = loaded.intervals
        customFont = loaded.font
        fontScope = loaded.fontScope
    }

    private data class LoadedState(
        val mode: ThemeMode,
        val lightAccent: ThemeAccent,
        val darkAccent: ThemeAccent,
        val language: AppLanguage?,
        val expanded: Set<String>,
        val expandedVolumes: Set<String>,
        val aliases: Map<String, String>,
        val intervals: CustomIntervals,
        val font: CustomFontUi?,
        val fontScope: FontScope,
        val fontFallback: Boolean,
    )

    fun close() {
        scope.cancel()
        runCatching { session?.close() }
        session = null
    }

    // ------------------------------------------------------------------ navigation

    private fun navigate(target: Screen) {
        backStack.add(screen)
        screen = target
    }

    fun back() {
        val previous = backStack.removeLastOrNull() ?: return
        screen = previous
        when (previous) {
            Screen.Home, Screen.Settings -> refreshHome()
            Screen.Stats -> refreshStats()
            Screen.Browse -> reloadBrowse()
            is Screen.NoteDetail -> reloadNoteDetail(previous.noteId)
            is Screen.PackageSettings -> reloadPackageSettings(previous.packageName)
            else -> Unit
        }
    }

    fun goHome() {
        backStack.clear()
        screen = Screen.Home
        refreshHome()
    }

    /** Switches between the root tabs; pushed screens (study, browse…) are dropped. */
    fun selectTab(tab: AppTab) {
        val root = when (tab) {
            AppTab.DECKS -> Screen.Home
            AppTab.STATS -> Screen.Stats
            AppTab.SETTINGS -> Screen.Settings
        }
        val onRoot = screen == root
        if (!onRoot) {
            backStack.clear()
            screen = root
        }
        if (tab == AppTab.STATS) refreshStats() else refreshHome()
    }

    // ------------------------------------------------------------------ statistics

    private data class StatsLoad(val packages: List<String>, val selected: String?, val stats: StudyStats)

    /** Re-aggregates review history for the selected package (or all packages when none is selected). */
    fun refreshStats() {
        if (stats.stats == null) stats = stats.copy(loading = true, error = null)
        val requested = stats.selectedPackage
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val now = System.currentTimeMillis()
                    val packages = groupByPackage(store.decks(now)).map { it.name }
                    val stored = requested ?: store.getSetting(KEY_STATS_PACKAGE)?.takeIf { it.isNotBlank() }
                    val selected = stored?.takeIf { it in packages }
                    StatsLoad(
                        packages = packages,
                        selected = selected,
                        stats = StudyStatsCalculator.compute(
                            events = store.reviewEvents(selected),
                            reviewedCardDues = store.reviewedCardDues(selected),
                            newAvailable = store.newCardCount(selected),
                            now = now,
                            zone = ZoneId.systemDefault(),
                        ),
                    )
                }
            }
            if (requested != null && stats.selectedPackage != requested) return@launch
            stats = result.fold(
                onSuccess = { StatsUi(loading = false, stats = it.stats, packages = it.packages, selectedPackage = it.selected) },
                onFailure = { stats.copy(loading = false, error = strings.statsLoadFailed(it.message ?: strings.unknownError)) },
            )
        }
    }

    /** Switches the stats tab between all packages (null) and one package, persisted across launches. */
    fun selectStatsPackage(packageName: String?) {
        val valid = packageName?.takeIf { it in stats.packages }
        if (stats.selectedPackage == valid) return
        stats = stats.copy(selectedPackage = valid, loading = true, error = null)
        scope.launch {
            withContext(Dispatchers.IO) { runCatching { store.setSetting(KEY_STATS_PACKAGE, valid.orEmpty()) } }
            refreshStats()
        }
    }

    // ------------------------------------------------------------------ home

    fun refreshHome() {
        scope.launch {
            val wantFocus = initialFocusPending
            initialFocusPending = false
            val loaded = runCatching {
                withContext(Dispatchers.IO) {
                    val now = System.currentTimeMillis()
                    HomeLoad(
                        ui = HomeUi(
                            loading = false,
                            decks = store.decks(now),
                            notes = store.noteCount(),
                            cards = store.cardCount(),
                            reviewedToday = store.reviewedSince(startOfToday()),
                            totalReviews = store.reviewedSince(0),
                        ),
                        focusDeckId = if (wantFocus) store.newestDueDeckId(now) else null,
                    )
                }
            }
            loaded.onSuccess { result ->
                home = result.ui
                result.focusDeckId?.let { applyHomeFocus(it) }
            }.onFailure { error ->
                home = HomeUi(loading = false)
                notice = strings.loadFailed(error.message ?: strings.unknownError)
            }
        }
    }

    private data class HomeLoad(val ui: HomeUi, val focusDeckId: Long?)

    /**
     * Expands the package and 卡册 around [deckId] when needed and asks the home list to scroll
     * there. Called once after a cold start so reopening the app lands on the deck that holds
     * the newest due card.
     */
    private fun applyHomeFocus(deckId: Long) {
        val deck = home.decks.firstOrNull { it.id == deckId } ?: return
        val group = groupByPackage(home.decks).firstOrNull { it.name == deck.packageName }
        var changed = false
        if (group != null && !group.isSingleDeck && deck.packageName !in expandedHomePackages) {
            expandedHomePackages = expandedHomePackages + deck.packageName
            changed = true
        }
        val volumeKey = deck.volumeKey
        if (volumeKey != null && volumeKey !in expandedHomeVolumes) {
            expandedHomeVolumes = expandedHomeVolumes + volumeKey
            changed = true
        }
        if (changed) persistHomeFoldState()
        homeFocusDeckId = deckId
        homeArrivalDeckId = deckId
    }

    fun consumeHomeFocus() {
        homeFocusDeckId = null
    }

    fun toggleHomePackage(packageName: String) {
        expandedHomePackages = if (packageName in expandedHomePackages) {
            expandedHomePackages - packageName
        } else {
            expandedHomePackages + packageName
        }
        persistHomeFoldState()
    }

    fun toggleHomeVolume(volumeKey: String) {
        expandedHomeVolumes = if (volumeKey in expandedHomeVolumes) {
            expandedHomeVolumes - volumeKey
        } else {
            expandedHomeVolumes + volumeKey
        }
        persistHomeFoldState()
    }

    private fun persistHomeFoldState() {
        val packages = expandedHomePackages
        val volumes = expandedHomeVolumes
        scope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    store.setSetting(KEY_HOME_EXPANDED, FicheStore.encodeStringArray(packages.toList()))
                    store.setSetting(KEY_HOME_EXPANDED_VOLUMES, FicheStore.encodeStringArray(volumes.toList()))
                }
            }
        }
    }

    /** Renames the display name of a package; blank or the canonical name restores the original. */
    fun renamePackage(canonicalName: String, newName: String) {
        val trimmed = newName.trim()
        val alias = trimmed.takeIf { it.isNotEmpty() && it != canonicalName }
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) { store.setPackageAlias(canonicalName, alias) }
            }
            result.onSuccess {
                packageAliases = if (alias == null) {
                    packageAliases - canonicalName
                } else {
                    packageAliases + (canonicalName to alias)
                }
                notice = if (alias == null) strings.restoredNameNotice(canonicalName) else strings.renamedNotice(alias)
            }.onFailure { notice = strings.renameFailed(it.message ?: strings.unknownError) }
        }
    }

    // ------------------------------------------------------------------ study

    fun openStudy(deckId: Long, deckName: String) {
        homeArrivalDeckId = null
        navigate(Screen.Study(deckId, deckName))
        study = StudyUi(deckId = deckId, deckName = deckName, loading = true)
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val resolvedName = store.deckName(deckId) ?: deckName
                    val config = store.packageConfig(resolvedName.substringBefore("::"))
                    val due = store.dueCards(deckId, System.currentTimeMillis())
                    val ordered = if (config.order == StudyOrder.SHUFFLED) due.shuffled() else due
                    Triple(resolvedName, ordered, config.renderOptions())
                }
            }.onSuccess { (resolvedName, cards, options) ->
                study = StudyUi(
                    deckId = deckId, deckName = resolvedName, loading = false,
                    cards = cards, shownAtMs = System.currentTimeMillis(), options = options,
                )
            }.onFailure { error ->
                study = StudyUi(deckId, deckName, loading = false, error = error.message ?: strings.cardLoadFailed)
            }
        }
    }

    fun reveal() {
        val ui = study ?: return
        val card = ui.current ?: return
        if (ui.revealed || ui.loading) return
        if (card.content.choice != null) {
            submitChoice()
            return
        }
        val now = System.currentTimeMillis()
        study = ui.copy(
            revealed = true,
            previews = intervalScheduler.preview(card.srs, now),
            shownAtMs = now,
        )
    }

    /** Selects / deselects an option for a choice card before it is submitted. */
    fun toggleChoice(index: Int) {
        val ui = study ?: return
        val card = ui.current ?: return
        val choice = card.content.choice ?: return
        if (ui.revealed || ui.loading || index !in choice.options.indices) return
        val next = if (choice.multiple) {
            if (index in ui.choiceSelection) ui.choiceSelection - index else ui.choiceSelection + index
        } else {
            setOf(index)
        }
        study = ui.copy(choiceSelection = next)
    }

    /** Grades the current selection and reveals the result with FSRS previews. */
    fun submitChoice() {
        val ui = study ?: return
        val card = ui.current ?: return
        val choice = card.content.choice ?: return
        if (ui.revealed || ui.loading || ui.choiceSelection.isEmpty()) return
        val now = System.currentTimeMillis()
        study = ui.copy(
            revealed = true,
            choiceCorrect = choice.isCorrect(ui.choiceSelection),
            previews = intervalScheduler.preview(card.srs, now),
            shownAtMs = now,
        )
    }

    fun rate(rating: Rating) {
        val ui = study ?: return
        val card = ui.current ?: return
        if (!ui.revealed) return
        val now = System.currentTimeMillis()
        val outcome = intervalScheduler.review(card.srs, rating, now, durationMs = (now - ui.shownAtMs).coerceAtLeast(0))
        study = ui.copy(
            cards = ui.cards.toMutableList().also { it[ui.index] = card.copy(srs = outcome.card) },
            index = ui.index + 1,
            revealed = false,
            previews = emptyList(),
            reviewed = ui.reviewed + 1,
            shownAtMs = now,
            choiceSelection = emptySet(),
            choiceCorrect = null,
        )
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) { store.recordReview(card.cardId, outcome.card, outcome.log) }
            }.onFailure { notice = strings.saveReviewFailed(it.message ?: strings.unknownError) }
        }
    }

    // ------------------------------------------------------------------ import

    fun startImportFromUri(uri: Uri) {
        navigate(Screen.Import)
        val displayName = queryDisplayName(uri) ?: uri.lastPathSegment?.substringAfterLast('/') ?: strings.importFallbackDeckName
        importState = ImportUi(stage = ImportUi.Stage.COPYING, fileName = displayName)
        scope.launch {
            val cacheFile = File(appContext.cacheDir, "import-${System.currentTimeMillis()}.apkg")
            val opened = runCatching {
                withContext(Dispatchers.IO) {
                    val input = appContext.contentResolver.openInputStream(uri) ?: error(strings.cannotReadFile)
                    input.use { source -> cacheFile.outputStream().use { source.copyTo(it) } }
                }
            }
            if (opened.isFailure) {
                importState = ImportUi(
                    stage = ImportUi.Stage.ERROR, fileName = displayName,
                    error = opened.exceptionOrNull()?.message ?: strings.readFileFailed,
                )
                return@launch
            }
            importState = ImportUi(stage = ImportUi.Stage.PARSING, fileName = displayName)
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    session?.close()
                    val newSession = importer.open(cacheFile, displayName)
                    session = newSession
                    newSession.preview()
                }
            }
            cacheFile.delete()
            result.onSuccess { preview ->
                importState = ImportUi(
                    stage = ImportUi.Stage.READY,
                    fileName = displayName,
                    preview = preview,
                    mappings = preview.noteTypes.associate { it.id to it.mapping },
                )
            }.onFailure { error ->
                importState = ImportUi(
                    stage = ImportUi.Stage.ERROR,
                    fileName = displayName,
                    error = strings.parseFailed(error.message),
                )
            }
        }
    }

    fun commitImport() {
        val current = importState
        val active = session ?: return
        if (current.stage != ImportUi.Stage.READY) return
        importState = current.copy(stage = ImportUi.Stage.COMMITTING)
        val mappings = current.mappings
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) { active.commit(mappings) }
            }.onSuccess { result ->
                runCatching { session?.close() }
                session = null
                importState = importState.copy(stage = ImportUi.Stage.DONE, result = result)
                refreshHome()
            }.onFailure { error ->
                importState = importState.copy(stage = ImportUi.Stage.ERROR, error = error.message ?: strings.writeDbFailed)
            }
        }
    }

    fun cancelImport() {
        if (importState.stage == ImportUi.Stage.COMMITTING) return
        runCatching { session?.close() }
        session = null
        importState = ImportUi()
        back()
    }

    // ------------------------------------------------------------------ browse & note preview

    fun openBrowse() {
        navigate(Screen.Browse)
        browse = BrowseUi(loading = true)
        reloadBrowse()
    }

    private data class BrowseLoad(
        val packages: List<String>,
        val selected: String?,
        val decks: List<DeckSummary>,
        val results: List<NoteRow>,
        val byDeck: Map<Long, List<NoteRow>>,
    )

    private fun reloadBrowse() {
        val snapshotQuery = browse.query
        val requestedPackage = browse.selectedPackage
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val decks = store.decks(System.currentTimeMillis())
                    val packages = groupByPackage(decks).map { it.name }
                    val stored = requestedPackage ?: store.getSetting(KEY_BROWSE_PACKAGE)?.takeIf { it.isNotBlank() }
                    val selected = stored?.takeIf { it in packages }
                    val visibleDecks = if (selected == null) decks else decks.filter { it.packageName == selected }
                    val visibleIds = visibleDecks.mapTo(HashSet()) { it.id }
                    val expandedDecks = browse.expandedDecks.filter { it in visibleIds }
                    val results = if (snapshotQuery.isNotBlank()) store.searchNotes(null, snapshotQuery, selected) else emptyList()
                    val byDeck = expandedDecks.associateWith { store.notesInDeck(it) }
                    BrowseLoad(packages, selected, visibleDecks, results, byDeck)
                }
            }
            if (browse.query != snapshotQuery) return@launch
            if (requestedPackage != null && browse.selectedPackage != requestedPackage) return@launch
            result.onSuccess { load ->
                browse = browse.copy(
                    loading = false,
                    packages = load.packages,
                    selectedPackage = load.selected,
                    decks = load.decks,
                    searchResults = load.results,
                    expandedDecks = load.byDeck.keys,
                    notesByDeck = browse.notesByDeck + load.byDeck,
                    loadingDecks = emptySet(),
                )
            }.onFailure {
                browse = browse.copy(loading = false)
            }
        }
    }

    /** Switches the card library between all packages (null) and one package. */
    fun selectBrowsePackage(packageName: String?) {
        val valid = packageName?.takeIf { it in browse.packages }
        if (browse.selectedPackage == valid) return
        browse = browse.copy(
            selectedPackage = valid,
            expandedDecks = emptySet(),
            notesByDeck = emptyMap(),
            loadingDecks = emptySet(),
            loading = true,
        )
        scope.launch {
            withContext(Dispatchers.IO) { runCatching { store.setSetting(KEY_BROWSE_PACKAGE, valid.orEmpty()) } }
            reloadBrowse()
        }
    }

    fun setBrowseQuery(query: String) {
        if (browse.query == query) return
        browse = browse.copy(query = query)
        reloadBrowse()
    }

    fun toggleBrowseDeck(deckId: Long) {
        val expanded = browse.expandedDecks
        if (deckId in expanded) {
            browse = browse.copy(expandedDecks = expanded - deckId)
            return
        }
        browse = browse.copy(expandedDecks = expanded + deckId, loadingDecks = browse.loadingDecks + deckId)
        scope.launch {
            val notes = runCatching { withContext(Dispatchers.IO) { store.notesInDeck(deckId) } }.getOrNull()
            if (notes == null) {
                notice = strings.browseDeckNotesFailed
                browse = browse.copy(
                    expandedDecks = browse.expandedDecks - deckId,
                    loadingDecks = browse.loadingDecks - deckId,
                )
            } else {
                browse = browse.copy(
                    notesByDeck = browse.notesByDeck + (deckId to notes),
                    loadingDecks = browse.loadingDecks - deckId,
                )
            }
        }
    }

    fun openNoteDetail(noteId: Long) {
        navigate(Screen.NoteDetail(noteId))
        noteDetail = NoteDetailUi(noteId = noteId, loading = true)
        reloadNoteDetail(noteId)
    }

    private fun reloadNoteDetail(noteId: Long) {
        scope.launch {
            val ui = runCatching {
                withContext(Dispatchers.IO) {
                    val note = store.noteById(noteId)
                    val options = store.packageOfNote(noteId)
                        ?.let { store.packageConfig(it).renderOptions() }
                        ?: RenderOptions()
                    NoteDetailUi(
                        noteId = noteId,
                        loading = false,
                        note = note,
                        cards = store.cardsOfNote(noteId),
                        options = options,
                        error = if (note == null) strings.noteMissing else null,
                    )
                }
            }.getOrElse { NoteDetailUi(noteId = noteId, loading = false, error = it.message ?: strings.cardDetailReadFailed) }
            if (noteDetail?.noteId == noteId) noteDetail = ui
        }
    }

    // ------------------------------------------------------------------ package settings

    fun openPackageSettings(packageName: String) {
        navigate(Screen.PackageSettings(packageName))
        packageSettings = PackageSettingsUi(packageName = packageName, loading = true)
        reloadPackageSettings(packageName)
    }

    private fun reloadPackageSettings(packageName: String) {
        scope.launch {
            val ui = runCatching {
                withContext(Dispatchers.IO) {
                    PackageSettingsUi(
                        packageName = packageName,
                        loading = false,
                        config = store.packageConfig(packageName),
                        noteTypes = store.noteTypes(packageName),
                    )
                }
            }.getOrElse { PackageSettingsUi(packageName, loading = false, error = it.message ?: strings.settingsLoadFailed) }
            if (packageSettings?.packageName == packageName) packageSettings = ui
        }
    }

    private fun updatePackageConfig(transform: (PackageConfig) -> PackageConfig) {
        val ui = packageSettings ?: return
        var next = transform(ui.config)
        // A custom face must keep at least one field on each side.
        if (next.frontKeys.isEmpty()) next = next.copy(frontKeys = ui.config.frontKeys)
        if (next.backKeys.isEmpty()) next = next.copy(backKeys = ui.config.backKeys)
        if (next == ui.config) {
            notice = strings.facesNeedOneField
            return
        }
        packageSettings = ui.copy(config = next)
        val pkg = ui.packageName
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) { store.savePackageConfig(pkg, next) }
            }.onFailure { notice = strings.saveSettingsFailed(it.message ?: strings.unknownError) }
        }
    }

    fun setPackageOrder(order: StudyOrder) = updatePackageConfig { it.copy(order = order) }

    fun setPackageDirection(direction: CardDirection) = updatePackageConfig { cfg ->
        if (cfg.customFields) {
            cfg.copy(direction = direction)
        } else {
            cfg.copy(
                direction = direction,
                frontKeys = PackageConfig.defaultFront(direction),
                backKeys = PackageConfig.defaultBack(direction),
            )
        }
    }

    fun setCustomFields(enabled: Boolean) = updatePackageConfig { cfg ->
        // Custom fields stay visible on the answer side by default, matching the automatic layout.
        val customIds = packageSettings?.noteTypes.orEmpty()
            .flatMap { it.mapping.customFields }
            .mapTo(LinkedHashSet()) { it.id }
        cfg.copy(
            customFields = enabled,
            frontKeys = PackageConfig.defaultFront(cfg.direction),
            backKeys = PackageConfig.defaultBack(cfg.direction) + customIds,
        )
    }

    fun toggleFrontKey(key: String) = updatePackageConfig { cfg ->
        if (cfg.customFields) {
            cfg.copy(frontKeys = toggleKey(cfg.frontKeys, key))
        } else {
            cfg.copy(
                customFields = true,
                frontKeys = toggleKey(cfg.frontKeys, key),
                backKeys = cfg.backKeys + packageCustomIds(),
            )
        }
    }

    fun toggleBackKey(key: String) = updatePackageConfig { cfg ->
        if (cfg.customFields) {
            cfg.copy(backKeys = toggleKey(cfg.backKeys, key))
        } else {
            cfg.copy(
                customFields = true,
                frontKeys = cfg.frontKeys,
                backKeys = toggleKey(cfg.backKeys + packageCustomIds(), key),
            )
        }
    }

    private fun packageCustomIds(): List<String> = packageSettings?.noteTypes.orEmpty()
        .flatMap { it.mapping.customFields }
        .map { it.id }

    private fun toggleKey(current: Set<String>, key: String): Set<String> =
        if (key in current) current - key else current + key

    fun applyNoteTypeMapping(noteTypeId: Long, mapping: FieldMapping) {
        val pkg = packageSettings?.packageName ?: return
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val rewritten = store.applyNoteTypeMapping(noteTypeId, mapping)
                    syncPackageConfigWithMapping(pkg, mapping)
                    rewritten
                }
            }.onSuccess { count ->
                notice = strings.mappingApplied(count)
                reloadPackageSettings(pkg)
            }.onFailure { notice = strings.applyMappingFailed(it.message ?: strings.unknownError) }
        }
    }

    /**
     * Keeps manual face selections in sync after a mapping change: drops keys of deleted custom
     * fields, adds newly created custom fields to the answer side, and never leaves a face empty.
     */
    private fun syncPackageConfigWithMapping(pkg: String, mapping: FieldMapping) {
        val cfg = store.packageConfig(pkg)
        if (!cfg.customFields) return
        val valid = HashSet<String>()
        FieldRole.entries.forEach { valid.add(it.name) }
        store.noteTypes(pkg).forEach { type -> type.mapping.customFields.forEach { valid.add(it.id) } }
        mapping.customFields.forEach { valid.add(it.id) }

        val front = LinkedHashSet<String>()
        cfg.frontKeys.forEach { if (it in valid) front.add(it) }
        val back = LinkedHashSet<String>()
        cfg.backKeys.forEach { if (it in valid) back.add(it) }
        for (custom in mapping.customFields) {
            if (custom.id !in front && custom.id !in back) back.add(custom.id)
        }
        if (front.isEmpty()) PackageConfig.defaultFront(cfg.direction).forEach { if (it in valid) front.add(it) }
        if (back.isEmpty()) PackageConfig.defaultBack(cfg.direction).forEach { if (it in valid) back.add(it) }
        if (front.isEmpty()) front.add(FieldRole.WORD.name)
        if (back.isEmpty()) back.add(FieldRole.DEFINITION.name)
        val next = cfg.copy(frontKeys = front, backKeys = back)
        if (next != cfg) store.savePackageConfig(pkg, next)
    }

    /** Deletes a whole package (all volumes, decks, notes, cards, schedules, config and alias). */
    fun deletePackage(packageName: String) {
        val displayName = packageAliases[packageName] ?: packageName
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) { store.deletePackage(packageName) }
            }
            result.onSuccess {
                expandedHomePackages = expandedHomePackages - packageName
                expandedHomeVolumes = expandedHomeVolumes.filterNotTo(HashSet()) { it.startsWith("$packageName::") }
                packageAliases = packageAliases - packageName
                packageSettings = null
                notice = strings.packageDeleted(displayName)
                back()
                refreshHome()
            }.onFailure { notice = strings.deletePackageFailed(it.message ?: strings.unknownError) }
        }
    }

    // ------------------------------------------------------------------ deck-wide actions

    /** Marks every (non-suspended) card of a deck as Easy: new schedules, no review logs. */
    fun markDeckMastered(deckId: Long, deckName: String) {
        val srs = intervalScheduler
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val now = System.currentTimeMillis()
                    val cards = store.cardsInDeck(deckId).filterNot { it.suspended }
                    val updates = cards.map { it.cardId to srs.review(it.srs, Rating.EASY, now).card }
                    store.updateCardSchedules(updates)
                    updates.size
                }
            }
            result.onSuccess { count ->
                notice = if (count == 0) {
                    strings.markedMasteredNone(leafName(deckName))
                } else {
                    strings.markedMastered(count, leafName(deckName))
                }
                refreshHome()
            }.onFailure { notice = strings.bulkActionFailed(it.message ?: strings.unknownError) }
        }
    }

    /** Puts every card of a deck back to brand-new, keeping review history. */
    fun resetDeckProgress(deckId: Long, deckName: String) {
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) { store.resetDeck(deckId, System.currentTimeMillis()) }
            }
            result.onSuccess { count ->
                notice = strings.resetProgress(count, leafName(deckName))
                refreshHome()
            }.onFailure { notice = strings.resetDeckFailed(it.message ?: strings.unknownError) }
        }
    }

    private fun leafName(deckName: String): String = deckName.substringAfterLast("::")

    // ------------------------------------------------------------------ settings & backup

    fun chooseTheme(mode: ThemeMode) {
        themeMode = mode
        scope.launch { withContext(Dispatchers.IO) { store.setSetting(KEY_THEME, mode.name) } }
    }

    fun chooseLightAccent(accent: ThemeAccent) {
        lightAccent = accent
        scope.launch { withContext(Dispatchers.IO) { store.setSetting(KEY_LIGHT_ACCENT, accent.name) } }
    }

    fun chooseDarkAccent(accent: ThemeAccent) {
        darkAccent = accent
        scope.launch { withContext(Dispatchers.IO) { store.setSetting(KEY_DARK_ACCENT, accent.name) } }
    }

    fun chooseLanguage(language: AppLanguage?) {
        this.language = language
        strings = AllStrings.forChoice(language, Locale.getDefault().language)
        Updater.texts = strings
        scope.launch { withContext(Dispatchers.IO) { store.setSetting(KEY_LANGUAGE, language?.tag.orEmpty()) } }
    }

    // ------------------------------------------------------------------ custom font

    private val fontsDir: File get() = File(appContext.filesDir, "fonts")
    private val customFontFile: File get() = File(fontsDir, "custom_font")

    /** Reads the persisted custom font; missing or corrupt files are removed and reported for fallback. */
    private fun loadStoredFont(): Pair<CustomFontUi?, Boolean> {
        val name = store.getSetting(KEY_FONT).orEmpty()
        if (name.isBlank()) return null to false
        val file = customFontFile
        val family = if (file.isFile) loadCustomFontFamily(file) else null
        if (family == null) {
            runCatching { file.delete() }
            runCatching { store.setSetting(KEY_FONT, "") }
            return null to true
        }
        return CustomFontUi(name, family) to false
    }

    /**
     * Imports a font file chosen with SAF. Invalid files (or ones that fail to parse) clear the
     * custom font and fall back to the system default font.
     */
    fun importCustomFont(uri: Uri) {
        val displayName = queryDisplayName(uri) ?: uri.lastPathSegment?.substringAfterLast('/') ?: strings.defaultFontName
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    fontsDir.mkdirs()
                    val pending = File(fontsDir, "pending_font")
                    val input = appContext.contentResolver.openInputStream(uri) ?: error(strings.cannotReadFile)
                    input.use { src ->
                        pending.outputStream().use { out ->
                            val buffer = ByteArray(64 * 1024)
                            var total = 0L
                            while (true) {
                                val n = src.read(buffer)
                                if (n < 0) break
                                total += n
                                if (total > MAX_FONT_BYTES) error(strings.fontTooLarge)
                                out.write(buffer, 0, n)
                            }
                        }
                    }
                    val family = loadCustomFontFamily(pending)
                    if (family == null) {
                        pending.delete()
                        error(strings.fontUnparsable)
                    }
                    val target = customFontFile
                    target.delete()
                    if (!pending.renameTo(target)) {
                        pending.copyTo(target, overwrite = true)
                        pending.delete()
                    }
                    store.setSetting(KEY_FONT, displayName)
                    CustomFontUi(displayName, family)
                }
            }
            result.onSuccess { font ->
                customFont = font
                notice = strings.appliedFontNotice(font.name)
            }.onFailure { error ->
                // Any failure falls back to the system default font.
                withContext(Dispatchers.IO) {
                    runCatching { File(fontsDir, "pending_font").delete() }
                    runCatching { customFontFile.delete() }
                    runCatching { store.setSetting(KEY_FONT, "") }
                }
                customFont = null
                val reason = error.message?.takeIf { it.isNotBlank() } ?: strings.cannotReadFile
                notice = strings.fontUnusableNotice(reason)
            }
        }
    }

    fun clearCustomFont() {
        scope.launch {
            withContext(Dispatchers.IO) {
                runCatching { customFontFile.delete() }
                runCatching { store.setSetting(KEY_FONT, "") }
            }
            customFont = null
            notice = strings.fontRestored
        }
    }

    fun setFontUiEnabled(enabled: Boolean) = updateFontScope(fontScope.copy(ui = enabled))

    fun setFontCardsEnabled(enabled: Boolean) = updateFontScope(fontScope.copy(cards = enabled))

    private fun updateFontScope(next: FontScope) {
        if (next == fontScope) return
        fontScope = next
        scope.launch {
            withContext(Dispatchers.IO) {
                runCatching {
                    store.setSetting(KEY_FONT_UI, if (next.ui) "1" else "0")
                    store.setSetting(KEY_FONT_CARDS, if (next.cards) "1" else "0")
                }
            }
        }
    }

    fun setCustomIntervalsEnabled(enabled: Boolean) = updateCustomIntervals(customIntervals.copy(enabled = enabled))

    fun setCustomInterval(rating: Rating, seconds: Long) = updateCustomIntervals(customIntervals.withSeconds(rating, seconds))

    private fun updateCustomIntervals(next: CustomIntervals) {
        if (next == customIntervals) return
        customIntervals = next
        scope.launch {
            withContext(Dispatchers.IO) {
                runCatching { store.setSetting(KEY_INTERVALS, FicheStore.encodeCustomIntervals(next)) }
            }
        }
    }

    fun exportBackup(uri: Uri) {
        backupMessage = strings.packagingBackup
        scope.launch {
            val result = runCatching { withContext(Dispatchers.IO) { writeBackup(uri) } }
            backupMessage = result.fold(
                onSuccess = { files -> strings.backupExported(files) },
                onFailure = { error -> strings.exportFailed(error.message ?: strings.unknownError) },
            )
        }
    }

    private fun writeBackup(uri: Uri): Int {
        val now = System.currentTimeMillis()
        val snapshot = File(appContext.cacheDir, "backup-" + now + ".sqlite")
        try {
            helper.writableDatabase.execSQL("VACUUM INTO '" + snapshot.absolutePath.replace("'", "''") + "'")
            val decks = store.decks(now)
            val manifest = BackupManifest(
                version = 1,
                createdAtMs = now,
                packages = groupByPackage(decks).size,
                decks = decks.size,
                notes = store.noteCount(),
                cards = store.cardCount(),
                reviews = store.reviewedSince(0),
            )
            val raw = appContext.contentResolver.openOutputStream(uri) ?: error(strings.cannotWriteLocation)
            raw.use { out ->
                ZipOutputStream(BufferedOutputStream(out)).use { zip ->
                    fun put(name: String, file: File) {
                        zip.putNextEntry(ZipEntry(name))
                        file.inputStream().buffered().use { it.copyTo(zip) }
                        zip.closeEntry()
                    }
                    put("fiche.db", snapshot)
                    var files = 1
                    zip.putNextEntry(ZipEntry(BackupArchive.MANIFEST_ENTRY))
                    zip.write(BackupArchive.encodeManifest(manifest).toByteArray(Charsets.UTF_8))
                    zip.closeEntry()
                    files++
                    mediaDir.listFiles()?.filter { it.isFile }?.forEach { file ->
                        put("media/" + file.name, file)
                        files++
                    }
                    return files
                }
            }
        } finally {
            snapshot.delete()
        }
    }

    /** Exports an Anki-importable .apkg with scheduling and review logs (optionally one package only). */
    fun exportAnkiPackage(uri: Uri, packageName: String? = null) {
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val out = appContext.contentResolver.openOutputStream(uri) ?: error(strings.cannotWriteLocation)
                    out.use { stream ->
                        PackageExporter(store, AndroidSqlDriver()).export(
                            packageName = packageName,
                            mediaDir = mediaDir,
                            workDir = File(appContext.cacheDir, "apkg-export"),
                            output = stream,
                        )
                    }
                }
            }
            result.onSuccess { stats ->
                notice = strings.ankiExported(stats.cards, stats.revlogs)
            }.onFailure { error ->
                notice = strings.exportFailed(error.message ?: strings.unknownError)
            }
        }
    }

    /** Copies and validates a selected backup .zip; shows a confirmation dialog when valid. */
    fun prepareRestore(uri: Uri) {
        if (restoring) return
        backupMessage = strings.restorePreparing
        scope.launch {
            val result = runCatching { withContext(Dispatchers.IO) { backupManager.prepareFromUri(uri) } }
            result.onSuccess { prepared ->
                pendingRestore = prepared
                backupMessage = null
            }.onFailure { error ->
                backupMessage = strings.restoreFailed(error.message ?: strings.unknownError)
            }
        }
    }

    fun cancelRestore() {
        val prepared = pendingRestore
        pendingRestore = null
        if (prepared != null) runCatching { prepared.zipFile.delete() }
    }

    /** Replaces the local database and media with the confirmed backup; rolls back on failure. */
    fun confirmRestore() {
        val prepared = pendingRestore ?: return
        if (restoring) return
        pendingRestore = null
        restoring = true
        backupMessage = strings.restorePreparing
        scope.launch {
            val result = runCatching { withContext(Dispatchers.IO) { backupManager.restore(prepared) } }
            result.onSuccess { inspection ->
                runCatching { session?.close() }
                session = null
                val loaded = runCatching { loadSettingsState() }.getOrNull()
                if (loaded != null) applyLoadedState(loaded)
                study = null
                browse = BrowseUi()
                noteDetail = null
                packageSettings = null
                importState = ImportUi()
                stats = StatsUi()
                home = HomeUi()
                backStack.clear()
                screen = Screen.Settings
                initialFocusPending = false
                backupMessage = strings.restoreDone(inspection.cardCount, inspection.reviewCount)
                refreshHome()
            }.onFailure { error ->
                runCatching { refreshHome() }
                backupMessage = strings.restoreFailed(error.message ?: strings.unknownError)
            }
            runCatching { prepared.zipFile.delete() }
            restoring = false
        }
    }

    fun wipeAllData() {
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    store.wipeAll()
                    mediaDir.listFiles()?.forEach { it.delete() }
                }
            }.onSuccess {
                stats = StatsUi()
                refreshHome()
            }.onFailure { notice = strings.wipeFailed(it.message ?: strings.unknownError) }
        }
    }

    fun clearNotice() {
        notice = null
    }

    fun clearBackupMessage() {
        backupMessage = null
    }

    fun postNotice(message: String) {
        notice = message
    }

    // ------------------------------------------------------------------ updates (GitHub Releases)

    val appVersion: String get() = BuildConfig.VERSION_NAME

    fun openUpdates() {
        navigate(Screen.Updates)
    }

    fun checkForUpdates() {
        if (update.checking || update.downloading) return
        update = update.copy(checking = true, error = null)
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) { Updater.checkLatest(BuildConfig.VERSION_NAME) }
            }
            update = result.fold(
                onSuccess = { check ->
                    update.copy(
                        checking = false,
                        checked = true,
                        error = null,
                        release = check.release,
                        hasUpdate = check.hasUpdate,
                        checkViaMirror = check.viaMirror,
                    )
                },
                onFailure = { error ->
                    update.copy(checking = false, checked = true, error = error.message ?: strings.checkUpdatesFailed)
                },
            )
        }
    }

    fun downloadUpdate() {
        val ui = update
        val release = ui.release ?: return
        val url = release.apkUrl ?: return
        if (ui.downloading) return
        val fileName = (release.apkName ?: "fiche-${release.version}.apk")
            .substringAfterLast('/')
            .substringAfterLast('\\')
        val target = File(File(appContext.filesDir, "updates"), fileName.ifBlank { "fiche-update.apk" })
        update = ui.copy(downloading = true, progress = 0f, downloadError = null, downloaded = null)
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val existingOk = target.isFile && target.length() > 0 &&
                        (release.apkSize <= 0L || target.length() == release.apkSize)
                    if (existingOk) {
                        DownloadedUpdate(release.version, target, target.length())
                    } else {
                        val outcome = Updater.downloadApk(
                            url = url,
                            target = target,
                            userAgent = Updater.userAgent(BuildConfig.VERSION_NAME),
                            onProgress = { p ->
                                withContext(Dispatchers.Main.immediate) {
                                    update = update.copy(progress = p)
                                }
                            },
                        )
                        DownloadedUpdate(release.version, target, outcome.size, outcome.viaMirror)
                    }
                }
            }
            result.onSuccess { downloaded ->
                update = update.copy(
                    downloading = false,
                    progress = 1f,
                    downloaded = downloaded,
                    downloadError = null,
                )
            }.onFailure { error ->
                update = update.copy(downloading = false, downloadError = error.message ?: strings.downloadFailed)
            }
        }
    }

    /** Hands the downloaded APK to the system package installer (asks for install permission first). */
    fun installDownloadedUpdate() {
        val downloaded = update.downloaded ?: return
        if (!appContext.packageManager.canRequestPackageInstalls()) {
            val settings = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${appContext.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { appContext.startActivity(settings) }
                .onFailure { notice = strings.installPermissionSettingsFailed(it.message ?: strings.unknownError) }
            notice = strings.allowInstallUnknownApps
            return
        }
        runCatching {
            val uri = FileProvider.getUriForFile(appContext, "${appContext.packageName}.files", downloaded.file)
            val intent = Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            appContext.startActivity(intent)
        }.onFailure { notice = strings.installerLaunchFailed(it.message ?: strings.unknownError) }
    }

    // ------------------------------------------------------------------ helpers

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    private fun startOfToday(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private companion object {
        const val KEY_THEME = "theme_mode"
        const val KEY_LIGHT_ACCENT = "accent_light"
        const val KEY_DARK_ACCENT = "accent_dark"
        const val KEY_LANGUAGE = "language"
        const val KEY_HOME_EXPANDED = "home_expanded"
        const val KEY_HOME_EXPANDED_VOLUMES = "home_expanded_volumes"
        const val KEY_INTERVALS = "custom_intervals"
        const val KEY_FONT = "custom_font"
        const val KEY_FONT_UI = "font_use_ui"
        const val KEY_FONT_CARDS = "font_use_cards"
        const val KEY_STATS_PACKAGE = "stats_package"
        const val KEY_BROWSE_PACKAGE = "browse_package"
        const val MAX_FONT_BYTES = 32L * 1024 * 1024
    }
}
