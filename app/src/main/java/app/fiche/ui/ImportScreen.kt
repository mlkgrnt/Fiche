package app.fiche.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.fiche.data.ImportPreview
import app.fiche.data.ImportResult
import app.fiche.data.NoteTypePreview
import app.fiche.render.AnkiHtml
import app.fiche.render.CardLayout
import app.fiche.render.FieldMapping
import app.fiche.render.FieldRole

@Composable
fun ImportScreen(controller: FicheController) {
    val state = controller.importState
    val colors = MaterialTheme.colorScheme
    var editingTypeId by remember { mutableStateOf<Long?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            .systemBarsPadding(),
    ) {
        when (state.stage) {
            ImportUi.Stage.IDLE -> Unit
            ImportUi.Stage.COPYING -> LoadingPane("正在读取文件…", state.fileName ?: "")
            ImportUi.Stage.PARSING -> LoadingPane("正在解析 ${state.fileName ?: "牌组"}…", "解压数据库、读取笔记类型与媒体清单")
            ImportUi.Stage.COMMITTING -> LoadingPane("正在写入牌组…", "保存笔记、卡片与媒体文件")
            ImportUi.Stage.ERROR -> ErrorPane(
                message = state.error ?: "未知错误",
                onBack = { controller.cancelImport() },
            )
            ImportUi.Stage.READY -> {
                val preview = state.preview
                if (preview != null) {
                    ReadyPane(controller, preview, state.mappings) { editingTypeId = it }
                }
            }
            ImportUi.Stage.DONE -> {
                val result = state.result
                if (result != null) DonePane(result) { controller.goHome() }
            }
        }
    }

    val editing = editingTypeId
    val preview = state.preview
    if (state.stage == ImportUi.Stage.READY && preview != null && editing != null) {
        val noteType = preview.noteTypes.firstOrNull { it.id == editing }
        if (noteType != null) {
            MappingEditorDialog(
                title = noteType.name,
                subtitle = "${noteType.fields.size} 个字段 · ${noteType.noteCount} 条笔记",
                fields = noteType.fields,
                mapping = state.mappings[noteType.id] ?: noteType.mapping,
                onChange = { controller.updateImportMapping(noteType.id, it) },
                onDismiss = { editingTypeId = null },
                onConfirm = { editingTypeId = null },
                sampleFields = noteType.sampleFields,
            )
        }
    }
}

@Composable
private fun LoadingPane(title: String, subtitle: String) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator(color = colors.primary)
        Spacer(Modifier.height(20.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = colors.onBackground, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
private fun ErrorPane(message: String, onBack: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("导入失败", style = MaterialTheme.typography.headlineMedium, color = colors.onBackground)
        Spacer(Modifier.height(10.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
        Spacer(Modifier.height(24.dp))
        Button(onClick = onBack, shape = RoundedCornerShape(14.dp)) { Text("返回") }
    }
}

@Composable
private fun ReadyPane(
    controller: FicheController,
    preview: ImportPreview,
    mappings: Map<Long, FieldMapping>,
    onEdit: (Long) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { controller.cancelImport() }) { Text("‹ 取消") }
            Text(
                text = "导入预览",
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(64.dp))
        }
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp),
        ) {
            item { SummaryCard(preview) }
            item {
                Text(
                    text = "笔记类型与版式 · 点按调整字段",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.primary,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            items(preview.noteTypes, key = { it.id }) { noteType ->
                val mapping = mappings[noteType.id] ?: noteType.mapping
                NoteTypeCard(noteType, mapping) { onEdit(noteType.id) }
            }
            if (preview.deckNames.isNotEmpty()) {
                item {
                    Text(
                        text = "牌组：${preview.deckNames.joinToString("  /  ")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }
        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
            Button(
                onClick = { controller.commitImport() },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                Text(
                    text = "导入 ${preview.noteCount} 条笔记 · ${preview.cardCount} 张卡片",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}

@Composable
private fun SummaryCard(preview: ImportPreview) {
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.surfaceContainer, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp)) {
            Text(
                text = preview.fileName,
                style = MaterialTheme.typography.titleLarge,
                color = colors.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "笔记 ${preview.noteCount} · 卡片 ${preview.cardCount} · 媒体 ${preview.mediaCount}（${formatBytes(preview.mediaBytes)}）",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = "包格式：${packageLabel(preview)}",
                style = MaterialTheme.typography.bodySmall,
                color = colors.outline,
            )
        }
    }
}

@Composable
private fun NoteTypeCard(noteType: NoteTypePreview, mapping: FieldMapping, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        color = colors.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(noteType.name, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                    Text(
                        text = "${noteType.fields.size} 个字段 · ${noteType.noteCount} 条笔记" + if (noteType.isCloze) " · 填空" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                Text(mapping.layout.label, style = MaterialTheme.typography.titleSmall, color = colors.primary)
            }
            Spacer(Modifier.height(7.dp))
            Text(
                text = mapping.fields.indices.joinToString("   ") { i -> "${mapping.fields[i]}→${mapping.displayLabel(i)}" },
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DonePane(result: ImportResult, onDone: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text("导入完成", style = MaterialTheme.typography.headlineMedium, color = colors.onBackground)
        Spacer(Modifier.height(6.dp))
        Text(
            text = "牌组已经收进本机，按 FSRS-6 开始排程。",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
        )
        Spacer(Modifier.height(20.dp))
        Surface(color = colors.surfaceContainer, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
                StatRow("新增笔记", result.notesAdded)
                StatRow("更新笔记", result.notesUpdated)
                StatRow("新增卡片", result.cardsAdded)
                StatRow("跳过已有卡片", result.cardsSkipped)
                StatRow("写入媒体", result.mediaWritten)
                StatRow("涉及牌组", result.decksTouched)
            }
        }
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onDone,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(16.dp),
        ) {
            Text("回到牌组", style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun StatRow(label: String, value: Int) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text("$value", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
    }
}

private fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "${bytes} B"
    bytes < 1024 * 1024 -> "%.1f KB".format(bytes / 1024.0)
    else -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
}

private fun packageLabel(preview: ImportPreview): String = when (preview.metaVersion) {
    3 -> "现代官方导出 · zstd · schema ${preview.schemaVersion}"
    2 -> "旧版官方导出 · schema ${preview.schemaVersion}"
    else -> "第三方 / 旧版导出 · schema ${preview.schemaVersion}"
}
