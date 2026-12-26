package app.fiche.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import app.fiche.BuildConfig
import app.fiche.R
import app.fiche.data.groupByPackage
import app.fiche.i18n.AppLanguage
import app.fiche.srs.Rating
import app.fiche.ui.theme.ThemeAccent
import app.fiche.ui.theme.ThemePalette
import app.fiche.update.Repo
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong
import app.fiche.i18n.FicheStrings
import app.fiche.i18n.LocalStrings

private val s: FicheStrings @Composable get() = LocalStrings.current

@Composable
fun SettingsScreen(controller: FicheController) {
    val colors = MaterialTheme.colorScheme
    val noBrowserText = s.noBrowser
    val home = controller.home
    val uriHandler = LocalUriHandler.current
    var confirmWipe by remember { mutableStateOf(false) }
    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) controller.exportBackup(uri)
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) controller.prepareRestore(uri)
    }
    val ankiLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) controller.exportAnkiPackage(uri)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) controller.startImportFromUri(uri)
    }
    val fontLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) controller.importCustomFont(uri)
    }
    val packageGroups = groupByPackage(home.decks)
    val packageCount = packageGroups.size
    val volumeCount = packageGroups.sumOf { it.volumes.size }

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding(),
    ) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(16.dp))
            Text(
                text = s.settingsTitle,
                style = MaterialTheme.typography.headlineMedium,
                color = colors.onBackground,
            )
        }
        Spacer(Modifier.height(6.dp))
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { SectionLabel(s.sectionAppearance) }
            item {
                Surface(color = colors.surfaceContainer, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(vertical = 4.dp)) {
                        for (mode in ThemeMode.entries) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { controller.chooseTheme(mode) }
                                    .padding(horizontal = 12.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = controller.themeMode == mode,
                                    onClick = { controller.chooseTheme(mode) },
                                )
                                Text(modeLabel(mode), style = MaterialTheme.typography.bodyLarge, color = colors.onSurface)
                            }
                        }
                        AccentPicker(
                            title = s.lightAccentTitle,
                            dark = false,
                            selected = controller.lightAccent,
                            onSelect = { controller.chooseLightAccent(it) },
                        )
                        AccentPicker(
                            title = s.darkAccentTitle,
                            dark = true,
                            selected = controller.darkAccent,
                            onSelect = { controller.chooseDarkAccent(it) },
                        )
                        Text(
                            text = s.accentHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                        HorizontalDivider(
                            color = colors.outlineVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        )
                        Text(
                            text = s.languageSection,
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.onSurface,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                        for (language in listOf<AppLanguage?>(null) + AppLanguage.entries) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { controller.chooseLanguage(language) }
                                    .padding(horizontal = 12.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = controller.language == language,
                                    onClick = { controller.chooseLanguage(language) },
                                )
                                Text(
                                    text = language?.nativeName ?: s.languageFollowSystem,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = colors.onSurface,
                                )
                            }
                        }
                        Text(
                            text = s.languageHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            item { SectionLabel(s.sectionFont) }
            item {
                Surface(color = colors.surfaceContainer, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        val font = controller.customFont
                        Text(s.customFontTitle, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = font?.let { s.currentFont(it.name) } ?: s.currentFontSystem,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                        if (font != null) {
                            val scope = controller.fontScope
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = when {
                                    scope.ui && scope.cards -> s.appliedBoth
                                    scope.ui -> s.appliedUiOnly
                                    scope.cards -> s.appliedCardsOnly
                                    else -> s.appliedNone
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.primary,
                            )
                            Spacer(Modifier.height(8.dp))
                            FontScopeRow(
                                title = s.fontScopeUi,
                                subtitle = s.fontScopeUiSub,
                                checked = scope.ui,
                                onChange = { controller.setFontUiEnabled(it) },
                            )
                            FontScopeRow(
                                title = s.fontScopeCards,
                                subtitle = s.fontScopeCardsSub,
                                checked = scope.cards,
                                onChange = { controller.setFontCardsEnabled(it) },
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Button(
                                onClick = { fontLauncher.launch(arrayOf("*/*")) },
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text(if (font == null) s.importFontFile else s.changeFont)
                            }
                            if (font != null) {
                                Spacer(Modifier.width(10.dp))
                                TextButton(onClick = { controller.clearCustomFont() }) { Text(s.restoreDefaultFont) }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = s.fontHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.outline,
                        )
                    }
                }
            }

            item { SectionLabel(s.sectionIntervals) }
            item {
                Surface(color = colors.surfaceContainer, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(s.customIntervalsTitle, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                                Text(
                                    text = if (controller.customIntervals.enabled) s.intervalsEnabledHint else s.intervalsDisabledHint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Switch(
                                checked = controller.customIntervals.enabled,
                                onCheckedChange = { controller.setCustomIntervalsEnabled(it) },
                            )
                        }
                        if (controller.customIntervals.enabled) {
                            Spacer(Modifier.height(8.dp))
                            for (rating in Rating.entries) {
                                IntervalRow(
                                    rating = rating,
                                    seconds = controller.customIntervals.secondsFor(rating),
                                    onChange = { controller.setCustomInterval(rating, it) },
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = s.intervalsFooter,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.outline,
                            )
                        }
                    }
                }
            }

            item { SectionLabel(s.sectionLocalData) }
            item {
                Surface(color = colors.surfaceContainer, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(horizontal = 18.dp, vertical = 8.dp)) {
                        StatLine(s.labelPackages, packageCount.toString())
                        if (volumeCount > 0) StatLine(s.labelVolumes, volumeCount.toString())
                        StatLine(s.labelDecks, home.decks.size.toString())
                        StatLine(s.labelNotes, home.notes.toString())
                        StatLine(s.labelCards, home.cards.toString())
                        StatLine(s.labelReviewedToday, home.reviewedToday.toString())
                        StatLine(s.labelTotalReviews, home.totalReviews.toString())
                    }
                }
            }

            item { SectionLabel(s.sectionBackup) }
            item {
                Surface(color = colors.surfaceContainer, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            text = s.backupBody,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = {
                                val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
                                backupLauncher.launch("fiche-backup-$stamp.zip")
                            },
                            shape = RoundedCornerShape(14.dp),
                        ) { Text(s.exportBackupButton) }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { restoreLauncher.launch(arrayOf("*/*")) },
                            enabled = !controller.restoring,
                            shape = RoundedCornerShape(14.dp),
                        ) { Text(s.restoreBackupButton) }
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
                                ankiLauncher.launch("fiche-anki-$stamp.apkg")
                            },
                            shape = RoundedCornerShape(14.dp),
                        ) { Text(s.exportAnkiButton) }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = s.exportAnkiHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.outline,
                        )
                        controller.backupMessage?.let { message ->
                            Spacer(Modifier.height(10.dp))
                            Text(message, style = MaterialTheme.typography.bodySmall, color = colors.primary)
                        }
                    }
                }
            }

            item { SectionLabel(s.sectionCloud) }
            item {
                Surface(color = colors.surfaceContainer, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            text = s.cloudBody,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = { importLauncher.launch(arrayOf("*/*")) },
                            shape = RoundedCornerShape(14.dp),
                        ) { Text(s.importAnkiPackage) }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                runCatching { uriHandler.openUri("https://ankiweb.net/") }
                                    .onFailure { controller.postNotice(noBrowserText) }
                            },
                            shape = RoundedCornerShape(14.dp),
                        ) { Text(s.openAnkiWeb) }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                runCatching { uriHandler.openUri("https://app.ankihub.net/") }
                                    .onFailure { controller.postNotice(noBrowserText) }
                            },
                            shape = RoundedCornerShape(14.dp),
                        ) { Text(s.openAnkiHub) }
                    }
                }
            }

            item { SectionLabel(s.sectionAbout) }
            item {
                Surface(color = colors.surfaceContainer, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(R.drawable.ic_fiche_logo),
                                contentDescription = null,
                                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = "Fiche ${BuildConfig.VERSION_NAME}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.onSurface,
                                )
                                Text(
                                    text = s.aboutBody,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = s.githubLine(Repo.URL),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.primary,
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = { controller.openUpdates() },
                                shape = RoundedCornerShape(14.dp),
                            ) { Text(s.downloadAndUpdates) }
                            OutlinedButton(
                                onClick = {
                                    runCatching { uriHandler.openUri(Repo.URL) }
                                        .onFailure { controller.postNotice(noBrowserText) }
                                },
                                shape = RoundedCornerShape(14.dp),
                            ) { Text(s.giveStar) }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = s.starCaption,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = s.licenseLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.outline,
                        )
                    }
                }
            }

            item { SectionLabel(s.sectionDangerOperations) }
            item {
                Surface(color = colors.surfaceContainer, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(s.wipeTitle, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = s.wipeBody,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = { confirmWipe = true }) {
                            Text(s.wipeButton, color = colors.error)
                        }
                    }
                }
            }
        }
    }

    if (confirmWipe) {
        AlertDialog(
            onDismissRequest = { confirmWipe = false },
            title = { Text(s.wipeConfirmTitle, style = MaterialTheme.typography.headlineSmall) },
            text = { Text(s.wipeConfirmBody, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = {
                    confirmWipe = false
                    controller.wipeAllData()
                }) { Text(s.wipeConfirm, color = colors.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmWipe = false }) { Text(s.cancel) }
            },
        )
    }

    val pendingRestore = controller.pendingRestore
    if (pendingRestore != null) {
        val info = pendingRestore.inspection
        AlertDialog(
            onDismissRequest = { if (!controller.restoring) controller.cancelRestore() },
            title = { Text(s.restoreConfirmTitle, style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    s.restoreConfirmBody(info.packageCount, info.cardCount, info.reviewCount),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { controller.confirmRestore() },
                    enabled = !controller.restoring,
                ) { Text(s.restoreConfirm, color = colors.error) }
            },
            dismissButton = {
                TextButton(
                    onClick = { controller.cancelRestore() },
                    enabled = !controller.restoring,
                ) { Text(s.cancel) }
            },
        )
    }
}

private enum class IntervalUnit(val label: String, val seconds: Long) {
    MINUTE("分钟", 60L),
    HOUR("小时", 3600L),
    DAY("天", 86_400L);

    companion object {
        fun bestFor(seconds: Long): IntervalUnit = when {
            seconds % DAY.seconds == 0L -> DAY
            seconds % HOUR.seconds == 0L -> HOUR
            else -> MINUTE
        }
    }
}

private fun formatIn(seconds: Long, unit: IntervalUnit): String {
    val value = seconds.toDouble() / unit.seconds
    val rounded = Math.round(value * 100.0) / 100.0
    return if (rounded == Math.floor(rounded)) rounded.toLong().toString()
    else String.format(Locale.US, "%.2f", rounded).trimEnd('0').trimEnd('.')
}

@Composable
private fun FontScopeRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = colors.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        Spacer(Modifier.width(10.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun IntervalRow(rating: Rating, seconds: Long, onChange: (Long) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val accent = ratingAccent(rating)
    var unit by remember(rating) { mutableStateOf(IntervalUnit.bestFor(seconds)) }
    var text by remember(rating) { mutableStateOf(formatIn(seconds, unit)) }
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = s.ratingLabel(rating),
            style = MaterialTheme.typography.titleSmall,
            color = accent,
            modifier = Modifier.width(42.dp),
        )
        OutlinedTextField(
            value = text,
            onValueChange = { input ->
                val filtered = input.filter { it.isDigit() || it == '.' }
                text = filtered
                filtered.toDoubleOrNull()?.takeIf { it > 0.0 }?.let { value ->
                    onChange(Math.round(value * unit.seconds).coerceAtLeast(1L))
                }
            },
            singleLine = true,
            modifier = Modifier.width(84.dp),
            textStyle = MaterialTheme.typography.bodyLarge,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        Spacer(Modifier.width(6.dp))
        for (option in IntervalUnit.entries) {
            FilterChip(
                selected = unit == option,
                onClick = {
                    if (unit != option) {
                        unit = option
                        text = formatIn(seconds, option)
                    }
                },
                label = { Text(unitLabel(option)) },
                modifier = Modifier.padding(start = 2.dp),
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp, start = 4.dp),
    )
}

@Composable
private fun modeLabel(mode: ThemeMode): String = when (mode) {
    ThemeMode.SYSTEM -> s.themeFollowSystem
    ThemeMode.LIGHT -> s.themeLight
    ThemeMode.DARK -> s.themeDark
}

@Composable
private fun unitLabel(unit: IntervalUnit): String = when (unit) {
    IntervalUnit.MINUTE -> s.unitMinute
    IntervalUnit.HOUR -> s.unitHour
    IntervalUnit.DAY -> s.unitDay
}

@Composable
private fun accentLabel(accent: ThemeAccent): String = when (accent) {
    ThemeAccent.INDIGO -> s.accentIndigo
    ThemeAccent.TEAL -> s.accentTeal
    ThemeAccent.GREEN -> s.accentGreen
    ThemeAccent.AMBER -> s.accentAmber
    ThemeAccent.ROSE -> s.accentRose
    ThemeAccent.VIOLET -> s.accentViolet
    ThemeAccent.SKY -> s.accentSky
}

@Composable
private fun AccentPicker(
    title: String,
    dark: Boolean,
    selected: ThemeAccent,
    onSelect: (ThemeAccent) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = colors.onSurface,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 4.dp),
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (accent in ThemeAccent.entries) {
            val scheme = if (dark) ThemePalette.dark(accent) else ThemePalette.light(accent)
            val isSelected = accent == selected
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    onClick = { onSelect(accent) },
                    shape = RoundedCornerShape(14.dp),
                    color = scheme.primary,
                    border = if (isSelected) BorderStroke(2.dp, colors.onSurface) else null,
                    modifier = Modifier.size(40.dp),
                ) {}
                Spacer(Modifier.height(2.dp))
                Text(
                    text = accentLabel(accent),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSelected) colors.primary else colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    val colors = MaterialTheme.colorScheme
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
    }
}
