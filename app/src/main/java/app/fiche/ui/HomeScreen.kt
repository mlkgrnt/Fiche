package app.fiche.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.lazy.LazyListState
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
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
import app.fiche.data.VolumeGroup
import app.fiche.data.groupByPackage
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(controller: FicheController, listState: LazyListState, onPickFile: () -> Unit) {
    val home = controller.home
    val colors = MaterialTheme.colorScheme
    val packages = groupByPackage(home.decks)
    val aliases = controller.packageAliases
    val arrivalDeckId = controller.homeArrivalDeckId
    val rows = homeRows(packages, controller.expandedHomePackages, controller.expandedHomeVolumes)
    var pending by remember { mutableStateOf<PendingDeckAction?>(null) }

    // The import button slides away while the list scrolls down so it never sits on top of
    // deck rows, then returns on any upward scroll or once the list is back at the top.
    var importButtonVisible by remember { mutableStateOf(true) }
    LaunchedEffect(listState) {
        var prevIndex = listState.firstVisibleItemIndex
        var prevOffset = listState.firstVisibleItemScrollOffset
        snapshotFlow {
            Triple(
                listState.isScrollInProgress,
                listState.firstVisibleItemIndex,
                listState.firstVisibleItemScrollOffset,
            )
        }.collect { (scrolling, index, offset) ->
            if (!listState.canScrollBackward) {
                importButtonVisible = true
            } else if (scrolling) {
                val forward = index > prevIndex || (index == prevIndex && offset > prevOffset)
                val backward = index < prevIndex || (index == prevIndex && offset < prevOffset)
                if (forward) importButtonVisible = false else if (backward) importButtonVisible = true
            }
            prevIndex = index
            prevOffset = offset
        }
    }

    // On a cold start the controller points at the deck of the newest due card; scroll there once
    // the row is on screen (the package and 卡册 around it have already been expanded).
    val focusDeckId = controller.homeFocusDeckId
    LaunchedEffect(focusDeckId, home.loading, rows) {
        val focus = focusDeckId ?: return@LaunchedEffect
        if (home.loading) return@LaunchedEffect
        if (home.decks.none { it.id == focus }) {
            controller.consumeHomeFocus()
            return@LaunchedEffect
        }
        val index = rows.indexOfFirst { it.focusDeckId == focus }
        if (index >= 0) {
            listState.scrollToItem(index)
            controller.consumeHomeFocus()
        }
    }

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
                    val volumeCount = packages.sumOf { it.volumes.size }
                    val summary = buildString {
                        append("${packages.size} 个卡包")
                        if (volumeCount > 0) append(" · $volumeCount 个卡册")
                        append(" · ${home.decks.size} 个牌组 · ${home.cards} 张卡片 · 今日已复习 ${home.reviewedToday} 张")
                    }
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 96.dp),
                    ) {
                        items(rows, key = { it.key }) { row ->
                            when (row) {
                                is HomeRow.SingleDeck -> SwipeableDeckCard(
                                    deck = row.deck,
                                    title = aliases[row.group.name] ?: row.group.name,
                                    sublabel = null,
                                    badge = if (row.deck.id == arrivalDeckId) "最新到期" else null,
                                    prominent = true,
                                    onStudy = { controller.openStudy(row.deck.id, row.deck.name) },
                                    onSettings = { controller.openPackageSettings(row.group.name) },
                                    onMastered = { pending = PendingDeckAction(row.deck, DeckBulkAction.MASTERED) },
                                    onReset = { pending = PendingDeckAction(row.deck, DeckBulkAction.RESET) },
                                )

                                is HomeRow.PackageHeader -> PackageHeader(
                                    group = row.group,
                                    title = aliases[row.group.name] ?: row.group.name,
                                    expanded = row.expanded,
                                    onToggle = { controller.toggleHomePackage(row.group.name) },
                                    onSettings = { controller.openPackageSettings(row.group.name) },
                                )

                                is HomeRow.VolumeHeader -> VolumeHeader(
                                    volume = row.volume,
                                    expanded = row.expanded,
                                    onToggle = { controller.toggleHomeVolume(row.volume.key) },
                                )

                                is HomeRow.DeckRow -> SwipeableDeckCard(
                                    deck = row.deck,
                                    title = row.deck.leafName,
                                    sublabel = row.deck.pathInVolume,
                                    badge = if (row.deck.id == arrivalDeckId) "最新到期" else null,
                                    prominent = false,
                                    modifier = if (row.inVolume) Modifier.padding(start = 12.dp) else Modifier,
                                    onStudy = { controller.openStudy(row.deck.id, row.deck.name) },
                                    onSettings = null,
                                    onMastered = { pending = PendingDeckAction(row.deck, DeckBulkAction.MASTERED) },
                                    onReset = { pending = PendingDeckAction(row.deck, DeckBulkAction.RESET) },
                                )

                                HomeRow.Footer -> Text(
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
        }

        AnimatedVisibility(
            visible = !home.loading && home.decks.isNotEmpty() && importButtonVisible,
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
            enter = slideInVertically { it / 2 } + fadeIn(),
            exit = slideOutVertically { it / 2 } + fadeOut(),
        ) {
            ExtendedFloatingActionButton(
                onClick = onPickFile,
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

/** Flat row model of the home list: package header → 卡册 header → deck cards. */
private sealed interface HomeRow {
    val key: String
    val focusDeckId: Long? get() = null

    data class SingleDeck(val group: PackageGroup, val deck: DeckSummary) : HomeRow {
        override val key: String get() = "deck-${deck.id}"
        override val focusDeckId: Long get() = deck.id
    }

    data class PackageHeader(val group: PackageGroup, val expanded: Boolean) : HomeRow {
        override val key: String get() = "pkg-${group.name}"
    }

    data class VolumeHeader(val volume: VolumeGroup, val expanded: Boolean) : HomeRow {
        override val key: String get() = "vol-${volume.key}"
    }

    data class DeckRow(val deck: DeckSummary, val inVolume: Boolean) : HomeRow {
        override val key: String get() = "deck-${deck.id}"
        override val focusDeckId: Long get() = deck.id
    }

    data object Footer : HomeRow {
        override val key: String get() = "footer"
    }
}

private fun homeRows(
    packages: List<PackageGroup>,
    expandedPackages: Set<String>,
    expandedVolumes: Set<String>,
): List<HomeRow> = buildList {
    for (group in packages) {
        if (group.isSingleDeck) {
            add(HomeRow.SingleDeck(group, group.decks[0]))
            continue
        }
        val packageExpanded = group.name in expandedPackages
        add(HomeRow.PackageHeader(group, packageExpanded))
        if (!packageExpanded) continue
        for (deck in group.decks) add(HomeRow.DeckRow(deck, inVolume = false))
        for (volume in group.volumes) {
            val volumeExpanded = volume.key in expandedVolumes
            add(HomeRow.VolumeHeader(volume, volumeExpanded))
            if (volumeExpanded) {
                for (deck in volume.decks) add(HomeRow.DeckRow(deck, inVolume = true))
            }
        }
    }
    add(HomeRow.Footer)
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

/** Top-level Anki deck (卡包) acting as a collapsible group around its 卡册 and decks. */
@Composable
private fun PackageHeader(
    group: PackageGroup,
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    onSettings: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val stats = buildString {
        if (group.volumes.isNotEmpty()) append("${group.volumes.size} 个卡册 · ")
        append("${group.allDecks.size} 个牌组 · 共 ${group.total} 张 · 新卡 ${group.newCards}")
    }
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
                            text = title,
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
                        text = stats,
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

/** Mid-level folder (卡册) inside a package, e.g. "A1" / "A2"; folds its decks independently. */
@Composable
private fun VolumeHeader(
    volume: VolumeGroup,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.surfaceVariant,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(start = 16.dp, end = 16.dp, top = 11.dp, bottom = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "卡册",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.primary,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = volume.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (expanded) "▾" else "▸",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.primary,
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${volume.decks.size} 个牌组 · 共 ${volume.total} 张 · 新卡 ${volume.newCards}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
            DueBadge(due = volume.due)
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
    title: String,
    sublabel: String?,
    badge: String? = null,
    prominent: Boolean,
    modifier: Modifier = Modifier,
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
        modifier = modifier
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
            title = title,
            sublabel = sublabel,
            badge = badge,
            prominent = prominent,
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
    title: String,
    sublabel: String?,
    badge: String?,
    prominent: Boolean,
    onStudy: () -> Unit,
    onSettings: (() -> Unit)?,
) {
    val colors = MaterialTheme.colorScheme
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
                if (badge != null) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.primary,
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(2.dp))
                }
                if (sublabel != null) {
                    Text(
                        text = sublabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.outline,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                }
                Text(
                    text = title,
                    style = if (prominent) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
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
