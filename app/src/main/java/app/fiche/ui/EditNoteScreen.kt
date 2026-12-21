package app.fiche.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.fiche.data.CardRecord
import app.fiche.render.CardLayout
import app.fiche.render.ExtraField
import app.fiche.render.NoteContent
import app.fiche.srs.CardState

@Composable
fun EditNoteScreen(controller: FicheController) {
    val ui = controller.editNote ?: return
    val colors = MaterialTheme.colorScheme
    val note = ui.note
    val stateKey = ui.noteId to note?.id

    var layout by remember(stateKey) { mutableStateOf(note?.layout ?: CardLayout.FIELDS) }
    var word by remember(stateKey) { mutableStateOf(note?.content?.word.orEmpty()) }
    var definition by remember(stateKey) { mutableStateOf(note?.content?.definition.orEmpty()) }
    var translation by remember(stateKey) { mutableStateOf(note?.content?.translation.orEmpty()) }
    var example by remember(stateKey) { mutableStateOf(note?.content?.example.orEmpty()) }
    var pronunciation by remember(stateKey) { mutableStateOf(note?.content?.pronunciation.orEmpty()) }
    var image by remember(stateKey) { mutableStateOf(note?.content?.image.orEmpty()) }
    val extras = remember(stateKey) {
        mutableStateListOf<ExtraField>().apply { addAll(note?.content?.extras.orEmpty()) }
    }
    var tagsText by remember(stateKey) { mutableStateOf(note?.tags?.joinToString(" ").orEmpty()) }
    var confirmDelete by remember(ui.noteId) { mutableStateOf(false) }

    fun buildContent(): NoteContent = NoteContent(
        layout = layout,
        word = word,
        definition = definition,
        translation = translation,
        example = example,
        pronunciation = pronunciation,
        image = image,
        extras = extras.filter { it.label.isNotBlank() || it.value.isNotBlank() },
    )

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            .systemBarsPadding(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 12.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { controller.back() }) { Text("‹ 返回") }
            Text(
                text = "编辑笔记",
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = {
                    controller.saveNote(
                        ui.noteId,
                        buildContent(),
                        tagsText.split(Regex("\\s+")).filter { it.isNotBlank() },
                    )
                },
                enabled = note != null,
            ) { Text("保存", style = MaterialTheme.typography.titleMedium) }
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
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Text("版式", style = MaterialTheme.typography.labelSmall, color = colors.primary)
                    Spacer(Modifier.padding(top = 2.dp))
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for (option in CardLayout.entries) {
                            FilterChip(
                                selected = layout == option,
                                onClick = { layout = option },
                                label = { Text(option.label) },
                            )
                        }
                    }
                    Spacer(Modifier.padding(top = 2.dp))
                    Text(layout.hint, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                item { FieldEditor("词条 word", word, maxLines = 3) { word = it } }
                item { FieldEditor("释义 definition", definition, maxLines = 6) { definition = it } }
                item { FieldEditor("翻译 translation", translation, maxLines = 4) { translation = it } }
                item { FieldEditor("例句 example", example, maxLines = 6) { example = it } }
                item { FieldEditor("读音 pronunciation", pronunciation, maxLines = 2) { pronunciation = it } }
                item { FieldEditor("图片 image（文件名 / URL / <img>）", image, maxLines = 2) { image = it } }

                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "附加字段",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.primary,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { extras.add(ExtraField("", "")) }) { Text("＋ 添加") }
                    }
                }
                itemsIndexed(extras) { index, extra ->
                    Surface(color = colors.surfaceContainer, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            OutlinedTextField(
                                value = extra.label,
                                onValueChange = { extras[index] = extra.copy(label = it) },
                                label = { Text("字段名") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                textStyle = MaterialTheme.typography.bodyMedium,
                            )
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(
                                value = extra.value,
                                onValueChange = { extras[index] = extra.copy(value = it) },
                                label = { Text("内容") },
                                minLines = 2,
                                maxLines = 6,
                                modifier = Modifier.fillMaxWidth(),
                                textStyle = MaterialTheme.typography.bodyMedium,
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { extras.removeAt(index) }) {
                                    Text("移除此字段", color = colors.error)
                                }
                            }
                        }
                    }
                }
                item { FieldEditor("标签（空格分隔）", tagsText, maxLines = 2) { tagsText = it } }

                item { Text("卡片与进度", style = MaterialTheme.typography.labelSmall, color = colors.primary) }
                ui.cards.forEach { card ->
                    item(key = "card-${card.id}") {
                        CardProgressRow(card, layout) { controller.resetCardProgress(card.id, ui.noteId) }
                    }
                }
                item {
                    TextButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("删除这条笔记", color = colors.error)
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("删除这条笔记？", style = MaterialTheme.typography.headlineSmall) },
            text = { Text("它下面的卡片、排程进度会一并删除，无法恢复。", style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    controller.deleteNote(ui.noteId)
                }) { Text("删除", color = colors.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun FieldEditor(label: String, value: String, maxLines: Int, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        minLines = 1,
        maxLines = maxLines,
        modifier = Modifier.fillMaxWidth(),
        textStyle = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
private fun CardProgressRow(card: CardRecord, layout: CardLayout, onReset: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val srs = card.srs
    val stateText = when {
        srs.stability == null -> "新卡 · 尚未学习"
        srs.state == CardState.LEARNING -> "学习中 · 第 ${srs.step + 1} 步"
        srs.state == CardState.RELEARNING -> "重学中 · 第 ${srs.step + 1} 步"
        else -> "复习中 · 稳定度 ${"%.1f".format(srs.stability)} 天 · 难度 ${"%.1f".format(srs.difficulty)}"
    }
    Surface(color = colors.surfaceContainer, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = if (layout == CardLayout.CLOZE) "填空 #${card.ord + 1}" else "卡片 ${card.ord + 1}",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.onSurface,
                )
                Text(
                    text = stateText + " · 已复习 ${srs.reps} 次 · 遗忘 ${srs.lapses} 次" +
                        if (card.suspended) " · 已暂停" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
            TextButton(onClick = onReset) {
                Text("重置进度", color = colors.primary)
            }
        }
    }
}
