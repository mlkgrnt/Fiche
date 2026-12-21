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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.fiche.data.NoteTypeRecord
import app.fiche.data.PackageConfig
import app.fiche.data.StudyOrder
import app.fiche.render.CardDirection
import app.fiche.render.FieldRole

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PackageSettingsScreen(controller: FicheController) {
    val ui = controller.packageSettings ?: return
    val colors = MaterialTheme.colorScheme
    val cfg = ui.config
    val displayName = controller.packageAliases[ui.packageName] ?: ui.packageName
    var editingTypeId by remember { mutableStateOf<Long?>(null) }
    var renaming by remember { mutableStateOf(false) }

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
                text = "卡包设置",
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(64.dp))
        }

        when {
            ui.loading -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.primary)
            }

            ui.error != null -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Text(ui.error, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }

            else -> LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Surface(color = colors.surfaceContainer, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = displayName,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = colors.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = { renaming = true }) {
                                    Text("重命名", color = colors.primary)
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "这些设置作用于「$displayName」以及它下面的所有卡册和牌组。",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                modifier = Modifier.padding(end = 8.dp),
                            )
                            if (displayName != ui.packageName) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "原始名称：${ui.packageName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.outline,
                                    modifier = Modifier.padding(end = 8.dp),
                                )
                            }
                        }
                    }
                }

                item { SectionLabel("学习顺序") }
                item {
                    Surface(color = colors.surfaceContainer, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                for (option in StudyOrder.entries) {
                                    FilterChip(
                                        selected = cfg.order == option,
                                        onClick = { controller.setPackageOrder(option) },
                                        label = { Text(option.label) },
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (cfg.order == StudyOrder.SEQUENTIAL) {
                                    "按到期时间与卡片顺序依次出卡。"
                                } else {
                                    "每次开始学习时，把这一轮待学的卡片重新打乱顺序。"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                    }
                }

                item { SectionLabel("学习方向") }
                item {
                    Surface(color = colors.surfaceContainer, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                for (option in CardDirection.entries) {
                                    FilterChip(
                                        selected = cfg.direction == option,
                                        onClick = { controller.setPackageDirection(option) },
                                        label = { Text(option.label) },
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "看词想义：正面显示词条，回忆释义与翻译。看义想词：正面显示释义/翻译，回忆词条。填空卡始终挖空出题，不受方向影响。",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                    }
                }

                item { SectionLabel("卡面与答案字段") }
                item {
                    Surface(color = colors.surfaceContainer, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("自定义显示字段", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                                    Text(
                                        text = if (cfg.customFields) "已启用：下面分别勾选卡面与答案要显示的字段。"
                                        else "关闭时按版式与学习方向自动决定。",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant,
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Switch(
                                    checked = cfg.customFields,
                                    onCheckedChange = { controller.setCustomFields(it) },
                                )
                            }
                            if (cfg.customFields) {
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = "启用自定义字段后，「学习方向」不再影响排版；填空题的挖空文本始终显示在卡面。下面列出应用内置分类和这个卡包里定义的自定义字段，点按开关。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.outline,
                                )
                                val customOptions = ui.noteTypes
                                    .flatMap { it.mapping.customFields }
                                    .distinctBy { it.id }
                                    .map { CategoryOption(it.id, it.label.trim().ifEmpty { "自定义字段" }, custom = true) }
                                val disabledRoles = ui.noteTypes.flatMapTo(HashSet()) { it.mapping.disabledRoles }
                                val options = FieldRole.entries
                                    .filter { it !in disabledRoles }
                                    .map { CategoryOption(it.name, it.label, custom = false) } + customOptions
                                CategoryPicker("卡面显示", cfg.frontKeys, options) { controller.toggleFrontKey(it) }
                                CategoryPicker("答案显示", cfg.backKeys, options) { controller.toggleBackKey(it) }
                            }
                        }
                    }
                }

                item { SectionLabel("字段映射") }
                item {
                    Surface(color = colors.surfaceContainer, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text(
                                text = "把 .apkg 笔记类型里的原始字段对应到 Fiche 的分类和版式。点开可以调整每个字段的分类、启用或禁用内置分类，或把「附加」拆成多个自定义字段；应用后按原始字段重写这个卡包里这类笔记的正文，卡片与复习进度不变。",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(10.dp))
                            if (ui.noteTypes.isEmpty()) {
                                Text(
                                    text = "这个卡包还没有保存字段映射。用当前版本重新导入同一个 .apkg 后，就能在这里调整（已有的学习进度会保留）。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.outline,
                                )
                            } else {
                                for ((index, record) in ui.noteTypes.withIndex()) {
                                    if (index > 0) Spacer(Modifier.height(8.dp))
                                    NoteTypeMappingRow(record) { editingTypeId = record.id }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val editing = editingTypeId
    val noteType = ui.noteTypes.firstOrNull { it.id == editing }
    if (!ui.loading && noteType != null) {
        var draft by remember(noteType.id, noteType.mapping) { mutableStateOf(noteType.mapping) }
        MappingEditorDialog(
            title = noteType.name,
            subtitle = "${noteType.fields.size} 个字段 · ${noteType.noteCount} 条笔记",
            fields = noteType.fields,
            mapping = draft,
            onChange = { draft = it },
            onDismiss = { editingTypeId = null },
            onConfirm = {
                controller.applyNoteTypeMapping(noteType.id, draft)
                editingTypeId = null
            },
            confirmLabel = "应用映射",
            dismissLabel = "取消",
            footerHint = DEFAULT_MAPPING_HINT,
        )
    }

    if (renaming) {
        var name by remember(ui.packageName, displayName) { mutableStateOf(displayName) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text("重命名卡包", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Column {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("卡包名称") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "只改显示名称，牌组路径与学习进度不变；重新导入同一个 .apkg 仍会归到这个卡包。原始名称「${ui.packageName}」，留空或改回原名即恢复。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        controller.renamePackage(ui.packageName, name)
                        renaming = false
                    },
                    enabled = name.trim().isNotEmpty(),
                ) { Text("保存") }
            },
            dismissButton = {
                Row {
                    if (displayName != ui.packageName) {
                        TextButton(
                            onClick = {
                                controller.renamePackage(ui.packageName, "")
                                renaming = false
                            },
                        ) { Text("恢复原名") }
                    }
                    TextButton(onClick = { renaming = false }) { Text("取消") }
                }
            },
        )
    }
}

private data class CategoryOption(val key: String, val label: String, val custom: Boolean)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryPicker(label: String, selected: Set<String>, options: List<CategoryOption>, onToggle: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Spacer(Modifier.height(12.dp))
    Text(label, style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
    Spacer(Modifier.height(4.dp))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        for (option in options) {
            FilterChip(
                selected = option.key in selected,
                onClick = { onToggle(option.key) },
                label = { Text(if (option.custom) "◆ ${option.label}" else option.label) },
            )
        }
    }
}

@Composable
private fun NoteTypeMappingRow(record: NoteTypeRecord, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        color = colors.surfaceVariant,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(record.name, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                    Text(
                        text = "${record.fields.size} 个字段 · ${record.noteCount} 条笔记" +
                            (if (record.isCloze) " · 填空" else "") +
                            (if (record.mapping.customFields.isNotEmpty()) " · ${record.mapping.customFields.size} 个自定义字段" else ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                Text(
                    text = "${record.mapping.layout.label} · 修改",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.primary,
                )
            }
            Spacer(Modifier.height(5.dp))
            Text(
                text = record.mapping.fields.indices.joinToString("   ") { i ->
                    "${record.mapping.fields[i]}→${record.mapping.displayLabel(i)}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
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
