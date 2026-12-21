package app.fiche.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import app.fiche.srs.Rating
import app.fiche.update.Repo
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

@Composable
fun SettingsScreen(controller: FicheController) {
    val colors = MaterialTheme.colorScheme
    val home = controller.home
    val uriHandler = LocalUriHandler.current
    var confirmWipe by remember { mutableStateOf(false) }
    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) controller.exportBackup(uri)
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
                text = "设置",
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
            item { SectionLabel("外观") }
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
                                Text(mode.label, style = MaterialTheme.typography.bodyLarge, color = colors.onSurface)
                            }
                        }
                    }
                }
            }

            item { SectionLabel("字体") }
            item {
                Surface(color = colors.surfaceContainer, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        val font = controller.customFont
                        Text("自定义字体", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = font?.let { "当前字体：${it.name}" } ?: "当前字体：系统默认",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                        if (font != null) {
                            val scope = controller.fontScope
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = when {
                                    scope.ui && scope.cards -> "已应用于：应用界面与卡片内容"
                                    scope.ui -> "已应用于：仅应用界面"
                                    scope.cards -> "已应用于：仅卡片内容"
                                    else -> "尚未应用到界面或卡片"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.primary,
                            )
                            Spacer(Modifier.height(8.dp))
                            FontScopeRow(
                                title = "应用界面",
                                subtitle = "标题、按钮、列表等应用界面文字",
                                checked = scope.ui,
                                onChange = { controller.setFontUiEnabled(it) },
                            )
                            FontScopeRow(
                                title = "卡片内容",
                                subtitle = "学习时卡片正反面的正文",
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
                                Text(if (font == null) "导入字体文件" else "更换字体")
                            }
                            if (font != null) {
                                Spacer(Modifier.width(10.dp))
                                TextButton(onClick = { controller.clearCustomFont() }) { Text("恢复默认字体") }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "支持 .ttf / .otf 字体文件，可分别选择用于应用界面或卡片内容；字体文件损坏或无法解析时会自动回退为系统默认字体。",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.outline,
                        )
                    }
                }
            }

            item { SectionLabel("评分间隔") }
            item {
                Surface(color = colors.surfaceContainer, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("自定义评分间隔", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                                Text(
                                    text = if (controller.customIntervals.enabled) {
                                        "已启用：重来 / 困难 / 良好 / 简单改用下面的固定间隔。"
                                    } else {
                                        "关闭时由 FSRS-6 按记忆稳定度计算四个按钮的间隔。"
                                    },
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
                                text = "按下某个按钮后，卡片会在对应的固定时间后再次出现；稳定度与难度仍由 FSRS 更新，关掉开关即可恢复纯 FSRS 间隔。",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.outline,
                            )
                        }
                    }
                }
            }

            item { SectionLabel("本机数据") }
            item {
                Surface(color = colors.surfaceContainer, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(horizontal = 18.dp, vertical = 8.dp)) {
                        StatLine("卡包", packageCount.toString())
                        if (volumeCount > 0) StatLine("卡册", volumeCount.toString())
                        StatLine("牌组", home.decks.size.toString())
                        StatLine("笔记", home.notes.toString())
                        StatLine("卡片", home.cards.toString())
                        StatLine("今日已复习", home.reviewedToday.toString())
                        StatLine("累计复习", home.totalReviews.toString())
                    }
                }
            }

            item { SectionLabel("备份") }
            item {
                Surface(color = colors.surfaceContainer, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            text = "把数据库和媒体文件打包成一个 .zip，存到你选择的位置。恢复功能还没做——先让数据留在自己手里。",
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
                        ) { Text("导出备份 .zip") }
                        controller.backupMessage?.let { message ->
                            Spacer(Modifier.height(10.dp))
                            Text(message, style = MaterialTheme.typography.bodySmall, color = colors.primary)
                        }
                    }
                }
            }

            item { SectionLabel("关于与更新") }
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
                                    text = "本地优先的 Anki .apkg 闪卡应用：原生 Compose 排版、FSRS-6 排程；无账号、无广告，数据仅存本机。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "GitHub · ${Repo.URL}",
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
                            ) { Text("下载与更新") }
                            OutlinedButton(
                                onClick = {
                                    runCatching { uriHandler.openUri(Repo.URL) }
                                        .onFailure { controller.postNotice("没有可以打开链接的浏览器") }
                                },
                                shape = RoundedCornerShape(14.dp),
                            ) { Text("给Fiche点Star") }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "点点Star谢谢喵 · 检查更新与下载 APK 都在这里",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "GPL-3.0 · 仅检查更新、下载安装包或点击 Star 时访问 GitHub",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.outline,
                        )
                    }
                }
            }

            item { SectionLabel("危险操作") }
            item {
                Surface(color = colors.surfaceContainer, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("清空本机数据", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "删除全部牌组、笔记、卡片、复习记录与媒体文件，主题、字体、评分间隔和包设置会保留。",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = { confirmWipe = true }) {
                            Text("清空全部数据", color = colors.error)
                        }
                    }
                }
            }
        }
    }

    if (confirmWipe) {
        AlertDialog(
            onDismissRequest = { confirmWipe = false },
            title = { Text("清空全部数据？", style = MaterialTheme.typography.headlineSmall) },
            text = { Text("所有牌组、笔记、卡片、复习记录和媒体都会被删除，无法恢复。", style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = {
                    confirmWipe = false
                    controller.wipeAllData()
                }) { Text("清空", color = colors.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmWipe = false }) { Text("取消") }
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
            text = rating.label,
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
                label = { Text(option.label) },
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
private fun StatLine(label: String, value: String) {
    val colors = MaterialTheme.colorScheme
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
    }
}
