package app.fiche.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.fiche.BuildConfig
import app.fiche.R
import app.fiche.data.DeckSummary
import app.fiche.data.PackageGroup
import app.fiche.data.groupByPackage
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(controller: FicheController, onPickFile: () -> Unit) {
    val home = controller.home
    val colors = MaterialTheme.colorScheme
    val packages = groupByPackage(home.decks)
    var pending by remember { mutableStateOf<PendingDeckAction?>(null) }

    Box(Modifier.fillMaxSize().background(colors.background)) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_fiche_logo),
                    contentDescription = null,
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp)),
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = "Fiche",
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 46.sp, lineHeight = 52.sp),
                    color = colors.onBackground,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { controller.openBrowse() }) { Text("卡片库") }
            }
            Spacer(Modifier.height(6.dp))

            when {
                home.loading -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.primary)
                }

                home.decks.isEmpty() -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    EmptyState(onPickFile)
                }

                else -> {
                    Text(
                        text = "${packages.size} 个包 · ${home.decks.size} 个牌组 · ${home.cards} 张卡片 · 今日已复习 ${home.reviewedToday} 张",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 96.dp),
                    ) {
                        for (group in packages) {
                            if (group.isSingleDeck) {
                                val deck = group.decks[0]
                                item(key = "deck-${deck.id}") {
                                    SwipeableDeckCard(
                                        deck = deck,
                                        showPath = false,
                                        onStudy = { controller.openStudy(deck.id, deck.name) },
                                        onSettings = { controller.openPackageSettings(group.name) },
                                        onMastered = { pending = PendingDeckAction(deck, DeckBulkAction.MASTERED) },
                                        onReset = { pending = PendingDeckAction(deck, DeckBulkAction.RESET) },
                                    )
                                }
                            } else {
                                val expanded = group.name in controller.expandedHomePackages
                                item(key = "pkg-${group.name}") {
                                    PackageHeader(
                                        group = group,
                                        expanded = expanded,
                                        onToggle = { controller.toggleHomePackage(group.name) },
                                        onSettings = { controller.openPackageSettings(group.name) },
                                    )
                                }
                                if (expanded) {
                                    items(group.decks, key = { it.id }) { deck ->
                                        SwipeableDeckCard(
                                            deck = deck,
                                            showPath = true,
                                            onStudy = { controller.openStudy(deck.id, deck.name) },
                                            onSettings = null,
                                            onMastered = { pending = PendingDeckAction(deck, DeckBulkAction.MASTERED) },
                                            onReset = { pending = PendingDeckAction(deck, DeckBulkAction.RESET) },
                                        )
                                    }
                                }
                            }
                        }
                        item {
                            Text(
                                text = "v${BuildConfig.VERSION_NAME} · FSRS-6 · 数据仅存本机",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.outline,
                                modifier = Modifier.padding(top = 6.dp, bottom = 6.dp),
                            )
                        }
                    }
                }
            }
        }

        if (!home.loading) {
            ExtendedFloatingActionButton(
                onClick = onPickFile,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(20.dp),
                containerColor = colors.primary,
                contentColor = colors.onPrimary,
                shape = RoundedCornerShape(18.dp),
                icon = { Text("＋", fontSize = 20.sp, fontWeight = FontWeight.Medium) },
                text = { Text("导入 .apkg", fontWeight = FontWeight.Medium) },
            )
        }
    }

    pending?.let { action ->
        DeckActionDialog(
            action = action,
            onDismiss = { pending = null },
            onConfirm = {
                pending = null
                when (action.kind) {
                    DeckBulkAction.MASTERED -> controller.markDeckMastered(action.deck.id, action.deck.name)
                    DeckBulkAction.RESET -> controller.resetDeckProgress(action.deck.id, action.deck.name)
                }
            },
        )
    }
}

@Composable
private fun EmptyState(onPickFile: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.surfaceContainer,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(24.dp)) {
            Text("还没有牌组", style = MaterialTheme.typography.headlineSmall, color = colors.onSurface)
            Spacer(Modifier.height(8.dp))
            Text(
                text = "导入 Anki 导出的 .apkg 文件：Fiche 会解析笔记、卡片和媒体，用原生卡片重新排版，再用 FSRS-6 安排复习。",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
            Spacer(Modifier.height(18.dp))
            Button(onClick = onPickFile, shape = RoundedCornerShape(14.dp)) {
                Text("选择 .apkg 文件")
            }
        }
    }
}

/** Top-level Anki deck acting as a collapsible package around its sub-decks. */
@Composable
private fun PackageHeader(
    group: PackageGroup,
    expanded: Boolean,
    onToggle: () -> Unit,
    onSettings: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = colors.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onToggle)
                    .padding(start = 18.dp, top = 14.dp, bottom = 14.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = group.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (expanded) "▾" else "▸",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.primary,
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "${group.decks.size} 个牌组 · 共 ${group.total} 张 · 新卡 ${group.newCards}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(8.dp))
                DueBadge(due = group.due)
            }
            TextButton(
                onClick = onSettings,
                modifier = Modifier.padding(end = 4.dp),
            ) { Text("设置", color = colors.primary) }
        }
    }
}

private enum class DeckBulkAction { MASTERED, RESET }

private data class PendingDeckAction(val deck: DeckSummary, val kind: DeckBulkAction)

/**
 * A deck card that reveals two trailing actions when swiped left: ↻ 重置进度 and ✓ 已学会.
 * Tapping the card while the actions are open closes them instead of entering the deck.
 */
@Composable
private fun SwipeableDeckCard(
    deck: DeckSummary,
    showPath: Boolean,
    onStudy: () -> Unit,
    onSettings: (() -> Unit)?,
    onMastered: () -> Unit,
    onReset: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val dark = isDarkScheme()
    val warning = warningAccent()
    val success = successAccent()
    val actionWidth = 64.dp
    // Opaque blends over the card surface: the actions sit on top of the card, not behind it.
    val tint = if (dark) 0.22f else 0.12f
    val resetContainer = lerp(colors.surfaceContainer, warning, tint)
    val masteredContainer = lerp(colors.surfaceContainer, success, tint)
    val totalWidthPx = with(LocalDensity.current) { (actionWidth * 2).toPx() }
    var offsetX by remember(deck.id) { mutableStateOf(0f) }
    var settleJob by remember(deck.id) { mutableStateOf<Job?>(null) }
    var open by remember(deck.id) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun settle(shouldOpen: Boolean) {
        open = shouldOpen
        val target = if (shouldOpen) -totalWidthPx else 0f
        settleJob?.cancel()
        settleJob = scope.launch {
            Animatable(offsetX).animateTo(target) { offsetX = value }
        }
    }

    // Actions snap the row shut before opening their dialog: the dialog pauses this window's
    // frame clock, so an animation started here would only finish after the dialog is dismissed.
    fun closeNow() {
        settleJob?.cancel()
        offsetX = 0f
        open = false
    }

    // The actions slide out over the right edge of the card instead of pushing the whole card
    // away, so the deck name stays readable while both actions are visible.
    val reveal = with(LocalDensity.current) { (-offsetX).toDp() }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .pointerInput(deck.id) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        settleJob?.cancel()
                        offsetX = (offsetX + dragAmount).coerceIn(-totalWidthPx, 0f)
                    },
                    onDragEnd = { settle(offsetX < -totalWidthPx * 0.4f) },
                    onDragCancel = { settle(offsetX < -totalWidthPx * 0.4f) },
                )
            },
    ) {
        DeckCard(
            deck = deck,
            showPath = showPath,
            onStudy = {
                if (open) settle(false) else onStudy()
            },
            onSettings = onSettings,
        )
        Box(Modifier.matchParentSize()) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(reveal)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(topEnd = 20.dp, bottomEnd = 20.dp)),
            ) {
                Row(
                    modifier = Modifier.align(Alignment.CenterEnd).requiredWidth(actionWidth * 2).fillMaxHeight(),
                ) {
                    SwipeAction(
                        icon = "↻",
                        label = "重置",
                        accent = warning,
                        container = resetContainer,
                        modifier = Modifier.width(actionWidth).fillMaxHeight(),
                        onClick = {
                            closeNow()
                            onReset()
                        },
                    )
                    SwipeAction(
                        icon = "✓",
                        label = "已学会",
                        accent = success,
                        container = masteredContainer,
                        modifier = Modifier.width(actionWidth).fillMaxHeight(),
                        onClick = {
                            closeNow()
                            onMastered()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SwipeAction(
    icon: String,
    label: String,
    accent: Color,
    container: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .background(container)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = icon,
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp),
            color = accent,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
            color = accent,
            maxLines = 1,
        )
    }
}

@Composable
private fun DeckActionDialog(
    action: PendingDeckAction,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val deck = action.deck
    val name = deck.leafName
    val mastered = action.kind == DeckBulkAction.MASTERED
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (mastered) "标为已学会？" else "重置这个牌组？",
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Text(
                text = if (mastered) {
                    "「$name」的 ${deck.total} 张卡片会全部按「简单」重新排期，之后按 FSRS 间隔复习；不写入复习记录，今日复习数不变。"
                } else {
                    "「$name」的 ${deck.total} 张卡片会回到新卡状态，复习进度、稳定度与复习次数清零，历史复习记录保留。"
                },
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = if (mastered) "标为已学会" else "重置",
                    color = if (mastered) successAccent() else MaterialTheme.colorScheme.error,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

@Composable
private fun DeckCard(
    deck: DeckSummary,
    showPath: Boolean,
    onStudy: () -> Unit,
    onSettings: (() -> Unit)?,
) {
    val colors = MaterialTheme.colorScheme
    val parentLabel = if (showPath) {
        deck.pathInPackage?.substringBeforeLast("::", missingDelimiterValue = "")?.ifEmpty { null }
    } else null
    Surface(
        onClick = onStudy,
        shape = RoundedCornerShape(20.dp),
        color = colors.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(start = 18.dp, end = if (onSettings != null) 4.dp else 16.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                if (parentLabel != null) {
                    Text(
                        text = parentLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.outline,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                }
                Text(
                    text = deck.leafName,
                    style = if (showPath) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                    color = colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "共 ${deck.total} 张 · 新卡 ${deck.newCards}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(12.dp))
            DueBadge(due = deck.due)
            if (onSettings != null) {
                TextButton(onClick = onSettings) { Text("设置", color = colors.primary) }
            }
        }
    }
}

@Composable
private fun DueBadge(due: Int) {
    val colors = MaterialTheme.colorScheme
    val active = due > 0
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = if (active) "$due" else "✓",
            style = MaterialTheme.typography.titleLarge,
            color = if (active) colors.primary else colors.outline,
        )
        Text(
            text = if (active) "待学" else "已清",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
            color = if (active) colors.primary else colors.outline,
        )
    }
}
