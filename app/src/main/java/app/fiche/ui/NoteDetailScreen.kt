package app.fiche.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.fiche.data.CardRecord
import app.fiche.render.CardLayout
import app.fiche.render.CardRender
import app.fiche.render.CardRenderer
import app.fiche.srs.CardState
import java.io.File

/**
 * Read-only preview of one note from the card library: every card rendered with the package's
 * current front/back options, plus its schedule state. No editing, deleting or resetting here —
 * the library only searches and browses.
 */
@Composable
fun NoteDetailScreen(controller: FicheController) {
    val ui = controller.noteDetail ?: return
    val colors = MaterialTheme.colorScheme
    val note = ui.note
    val mediaDir = controller.mediaDir

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            .systemBarsPadding(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { controller.back() }) { Text("‹ 返回") }
            Text(
                text = "卡片详情",
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(72.dp))
        }

        when {
            ui.loading -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.primary)
            }

            ui.error != null || note == null -> Column(
                modifier = Modifier.fillMaxWidth().weight(1f).padding(28.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(ui.error ?: "这条笔记不存在", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                Spacer(Modifier.height(16.dp))
                Button(onClick = { controller.back() }) { Text("返回") }
            }

            else -> LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Column(Modifier.padding(horizontal = 4.dp)) {
                        Text(
                            text = "只读预览 · ${note.noteType} · ${note.layout.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                        if (note.tags.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = note.tags.joinToString("  ") { "#$it" },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.outline,
                            )
                        }
                    }
                }
                if (ui.cards.isEmpty()) {
                    item {
                        val render = remember(note.id, note.content, ui.options) {
                            CardRenderer.render(note.content, -1, ui.options)
                        }
                        CardPreviewCard(
                            title = "卡片",
                            stateText = null,
                            render = render,
                            mediaDir = mediaDir,
                        )
                    }
                } else {
                    items(ui.cards, key = { it.id }) { card ->
                        val render = remember(card.id, note.id, note.content, ui.options) {
                            CardRenderer.render(
                                note.content,
                                if (note.layout == CardLayout.CLOZE) card.ord else -1,
                                ui.options,
                            )
                        }
                        CardPreviewCard(
                            title = if (note.layout == CardLayout.CLOZE) "填空 #${card.ord + 1}" else "卡片 ${card.ord + 1}",
                            stateText = cardStateText(card),
                            render = render,
                            mediaDir = mediaDir,
                        )
                    }
                }
                item {
                    Text(
                        text = "卡片库只读：这里的卡片来自导入的 .apkg。要改内容或标签，请在编辑工具里修改后重新导入（会保留复习进度）。",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.outline,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun CardPreviewCard(
    title: String,
    stateText: String?,
    render: CardRender,
    mediaDir: File,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.surfaceContainer,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
            if (stateText != null) {
                Spacer(Modifier.height(2.dp))
                Text(stateText, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            Spacer(Modifier.height(14.dp))
            Text("卡面", style = MaterialTheme.typography.labelSmall, color = colors.primary)
            Spacer(Modifier.height(6.dp))
            BlocksView(render.front, mediaDir)
            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = colors.outlineVariant)
            Spacer(Modifier.height(14.dp))
            Text("答案", style = MaterialTheme.typography.labelSmall, color = colors.primary)
            Spacer(Modifier.height(6.dp))
            if (render.back.isEmpty()) {
                Text("（这一面没有更多内容）", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            } else {
                BlocksView(render.back, mediaDir)
            }
        }
    }
}

private fun cardStateText(card: CardRecord): String {
    val srs = card.srs
    val state = when {
        card.suspended -> "已暂停"
        srs.stability == null -> "新卡 · 尚未学习"
        srs.state == CardState.LEARNING -> "学习中"
        srs.state == CardState.RELEARNING -> "重学中"
        else -> "复习中 · 稳定度 ${"%.1f".format(srs.stability)} 天"
    }
    val reps = if (srs.reps > 0) " · 已复习 ${srs.reps} 次" else ""
    return state + reps
}
