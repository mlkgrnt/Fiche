package app.fiche.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.fiche.i18n.LocalStrings
import app.fiche.ui.theme.FicheTheme
import kotlinx.coroutines.delay

@Composable
fun FicheApp(initialUri: Uri? = null, onUriConsumed: () -> Unit = {}) {
    val context = LocalContext.current
    val controller = remember { FicheController(context.applicationContext) }
    DisposableEffect(Unit) {
        onDispose { controller.close() }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) controller.startImportFromUri(uri)
    }
    // Kept above the screen switch so the deck list keeps its scroll position when study,
    // package settings or other pushed screens return to it.
    val homeListState = rememberLazyListState()
    LaunchedEffect(initialUri) {
        if (initialUri != null) {
            controller.startImportFromUri(initialUri)
            onUriConsumed()
        }
    }

    val dark = when (controller.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val font = controller.customFont
    val accent = if (dark) controller.darkAccent else controller.lightAccent
    FicheTheme(
        darkTheme = dark,
        accent = accent,
        uiFontFamily = font?.takeIf { controller.fontScope.ui }?.family,
        cardFontFamily = font?.takeIf { controller.fontScope.cards }?.family,
    ) {
        CompositionLocalProvider(LocalStrings provides controller.strings) {
        Box(Modifier.fillMaxSize()) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Column(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxWidth().weight(1f)) {
                        when (val screen = controller.screen) {
                            Screen.Home -> HomeScreen(controller, homeListState) { picker.launch(arrayOf("*/*")) }
                            Screen.Import -> {
                                BackHandler { controller.cancelImport() }
                                ImportScreen(controller)
                            }
                            is Screen.Study -> {
                                BackHandler { controller.back() }
                                StudyScreen(controller)
                            }
                            Screen.Browse -> {
                                BackHandler { controller.back() }
                                BrowseScreen(controller)
                            }
                            is Screen.NoteDetail -> {
                                BackHandler { controller.back() }
                                NoteDetailScreen(controller)
                            }
                            Screen.Stats -> StatsScreen(controller)
                            Screen.Settings -> SettingsScreen(controller)
                            is Screen.PackageSettings -> {
                                BackHandler { controller.back() }
                                PackageSettingsScreen(controller)
                            }
                            Screen.Updates -> {
                                BackHandler { controller.back() }
                                UpdatesScreen(controller)
                            }
                        }
                    }
                    if (controller.isRootTab) {
                        FicheNavBar(
                            current = controller.currentTab,
                            onSelect = { controller.selectTab(it) },
                        )
                    }
                }
            }

            val notice = controller.notice
            if (notice != null) {
                LaunchedEffect(notice) {
                    delay(2800)
                    controller.clearNotice()
                }
                Surface(
                    color = MaterialTheme.colorScheme.inverseSurface,
                    contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = if (controller.isRootTab) 104.dp else 88.dp),
                ) {
                    Text(
                        text = notice,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun FicheNavBar(current: AppTab, onSelect: (AppTab) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val s = LocalStrings.current
    NavigationBar(containerColor = colors.surfaceContainer, tonalElevation = 0.dp) {
        for (tab in AppTab.entries) {
            NavigationBarItem(
                selected = tab == current,
                onClick = { onSelect(tab) },
                icon = {
                    Text(
                        text = when (tab) {
                            AppTab.DECKS -> "▤"
                            AppTab.STATS -> "▦"
                            AppTab.SETTINGS -> "⚙"
                        },
                        style = MaterialTheme.typography.titleMedium,
                    )
                },
                label = {
                    Text(
                        when (tab) {
                            AppTab.DECKS -> s.navDecks
                            AppTab.STATS -> s.navStats
                            AppTab.SETTINGS -> s.navSettings
                        }
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = colors.primary,
                    selectedTextColor = colors.primary,
                    indicatorColor = colors.primaryContainer,
                    unselectedIconColor = colors.onSurfaceVariant,
                    unselectedTextColor = colors.onSurfaceVariant,
                ),
            )
        }
    }
}
