package app.fiche.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.fiche.data.StudyOrder
import app.fiche.render.CardDirection
import app.fiche.render.CardLayout
import app.fiche.render.FieldRole
import app.fiche.render.FieldTarget

private data class FieldEditRequest(val noteTypeId: Long, val fieldIndex: Int)

private data class FieldChipData(val key: String, val label: String, val fieldIndex: Int)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PackageSettingsScreen(controller: FicheController) {
    val ui = controller.packageSettings ?: return
    val colors = MaterialTheme.colorScheme
    val cfg = ui.config
    val displayName = controller.packageAliases[ui.packageName] ?: ui.packageName
    var renaming by remember { mutableStateOf(false) }
    var selectedTypeId by remember { mutableStateOf<Long?>(null) }
    var editingField by remember { mutableStateOf<FieldEditRequest?>(null) }
    var addingCustom by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val selectedType = ui.noteTypes.firstOrNull { it.id == selectedTypeId } ?: ui.noteTypes.firstOrNull()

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
                                        else "关闭时按版式与学习方向自动决定；点下面任意字段会自动开启自定义显示。",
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
                            if (ui.noteTypes.isEmpty() || selectedType == null) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "这个卡包还没有保存字段映射。用当前版本重新导入同一个 .apkg 后，就能在这里调整（已有的学习进度会保留）。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.outline,
                                )
                            } else {
                                if (ui.noteTypes.size > 1) {
                                    Spacer(Modifier.height(10.dp))
                                    Text("笔记类型", style = MaterialTheme.typography.labelSmall, color = colors.primary)
                                    Spacer(Modifier.height(4.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(0.dp),
                                    ) {
                                        for (record in ui.noteTypes) {
                                            FilterChip(
                                                selected = record.id == selectedType.id,
                                                onClick = { selectedTypeId = record.id },
                                                label = { Text(record.name) },
                                            )
                                        }
                                    }
                                }

                                val mapping = selectedType.mapping
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = "版式 · ${if (ui.noteTypes.size > 1) selectedType.name else "${selectedType.fields.size} 个字段"}" +
                                        " · ${selectedType.noteCount} 条笔记",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(4.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(0.dp),
                                ) {
                                    for (layout in CardLayout.entries) {
                                        FilterChip(
                                            selected = mapping.layout == layout,
                                            onClick = {
                                                if (mapping.layout != layout) {
                                                    controller.applyNoteTypeMapping(selectedType.id, mapping.withLayout(layout))
                                                }
                                            },
                                            label = { Text(layout.label) },
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = mapping.layout.hint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                )

                                val builtIns = FieldRole.entries.mapNotNull { role ->
                                    val index = mapping.indexOfRole(role) ?: return@mapNotNull null
                                    FieldChipData(key = role.name, label = role.label, fieldIndex = index)
                                }
                                val customs = mapping.fields.indices.mapNotNull { index ->
                                    val custom = mapping.customAt(index) ?: return@mapNotNull null
                                    FieldChipData(
                                        key = custom.id,
                                        label = custom.label.trim().ifBlank { mapping.rawName(index) },
                                        fieldIndex = index,
                                    )
                                }
                                val unused = mapping.fields.indices.filter { mapping.targetAt(it) == FieldTarget.Unused }
                                val allCustomIds = ui.noteTypes.flatMap { t -> t.mapping.customFields.map { it.id } }
                                val effectiveFront = cfg.frontKeys
                                val effectiveBack = if (cfg.customFields) cfg.backKeys else cfg.backKeys + allCustomIds

                                FaceCategoryGroup(
                                    title = "卡面显示",
                                    builtIns = builtIns,
                                    customs = customs,
                                    selected = effectiveFront,
                                    onToggle = { key -> controller.toggleFrontKey(key) },
                                    onLongPress = { index -> editingField = FieldEditRequest(selectedType.id, index) },
                                )
                                FaceCategoryGroup(
                                    title = "答案显示",
                                    builtIns = builtIns,
                                    customs = customs,
                                    selected = effectiveBack,
                                    onToggle = { key -> controller.toggleBackKey(key) },
                                    onLongPress = { index -> editingField = FieldEditRequest(selectedType.id, index) },
                                )

                                Spacer(Modifier.height(12.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(
                                        onClick = { addingCustom = true },
                                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                                    ) { Text("＋ 新增自定义字段") }
                                }

                                if (unused.isNotEmpty()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text("已删除的字段", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                                    Spacer(Modifier.height(4.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        for (index in unused) {
                                            FieldChip(
                                                label = "＋ ${mapping.rawName(index)}",
                                                selected = false,
                                                onClick = { editingField = FieldEditRequest(selectedType.id, index) },
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "点按已删除的字段可重新映射为内置字段或自定义字段。",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.outline,
                                    )
                                }

                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = "点按字段：切换它是否显示在对应面；长按字段：编辑这个字段的映射（改为其他内置字段 / 自定义名称）或删除映射。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                item { SectionLabel("危险操作") }
                item {
                    Surface(color = colors.surfaceContainer, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text("删除卡包", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "从本机删除「$displayName」下的所有卡册、牌组、笔记、卡片、复习记录，以及这个卡包的重命名、字段映射与显示设置。其他卡包与全局设置不受影响；媒体文件不会自动清理。",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(8.dp))
                            TextButton(onClick = { confirmDelete = true }) {
                                Text("删除这个卡包", color = colors.error)
                            }
                        }
                    }
                }
            }
        }
    }

    val editing = editingField
    val editingType = editing?.let { request -> ui.noteTypes.firstOrNull { it.id == request.noteTypeId } }
    if (!ui.loading && editing != null && editingType != null) {
        FieldEditDialog(
            noteType = editingType,
            fieldIndex = editing.fieldIndex,
            onDismiss = { editingField = null },
            onApply = { next ->
                editingField = null
                controller.applyNoteTypeMapping(editingType.id, next)
            },
        )
    }

    if (addingCustom && selectedType != null) {
        AddCustomFieldDialog(
            noteType = selectedType,
            onDismiss = { addingCustom = false },
            onApply = { next ->
                addingCustom = false
                controller.applyNoteTypeMapping(selectedType.id, next)
            },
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

    if (confirmDelete) {
        val packageDecks = controller.home.decks.filter { it.packageName == ui.packageName }
        val deckCount = packageDecks.size
        val cardCount = packageDecks.sumOf { it.total }
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("删除卡包？", style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    text = "「$displayName」下的 $deckCount 个牌组、$cardCount 张卡片及其复习进度都会被永久删除，无法恢复；这个卡包的重命名、字段映射与显示设置也会一并清除。",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        controller.deletePackage(ui.packageName)
                    },
                ) { Text("删除", color = colors.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("取消") }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FaceCategoryGroup(
    title: String,
    builtIns: List<FieldChipData>,
    customs: List<FieldChipData>,
    selected: Set<String>,
    onToggle: (String) -> Unit,
    onLongPress: (Int) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Spacer(Modifier.height(12.dp))
    Text(title, style = MaterialTheme.typography.titleSmall, color = colors.onSurface)
    Spacer(Modifier.height(6.dp))
    Text("内置字段", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
    Spacer(Modifier.height(4.dp))
    if (builtIns.isEmpty()) {
        Text(
            text = "（这个笔记类型没有匹配到内置字段）",
            style = MaterialTheme.typography.bodySmall,
            color = colors.outline,
        )
    } else {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for (item in builtIns) {
                FieldChip(
                    label = item.label,
                    selected = item.key in selected,
                    onClick = { onToggle(item.key) },
                    onLongClick = { onLongPress(item.fieldIndex) },
                )
            }
        }
    }
    Spacer(Modifier.height(8.dp))
    Text("自定义字段", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
    Spacer(Modifier.height(4.dp))
    if (customs.isEmpty()) {
        Text(
            text = "（还没有自定义字段）",
            style = MaterialTheme.typography.bodySmall,
            color = colors.outline,
        )
    } else {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for (item in customs) {
                FieldChip(
                    label = item.label,
                    selected = item.key in selected,
                    onClick = { onToggle(item.key) },
                    onLongClick = { onLongPress(item.fieldIndex) },
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FieldChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(10.dp)
    Surface(
        shape = shape,
        color = if (selected) colors.primaryContainer else Color.Transparent,
        contentColor = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
        border = BorderStroke(
            1.dp,
            if (selected) colors.primary.copy(alpha = 0.45f) else colors.outline.copy(alpha = 0.55f),
        ),
        modifier = Modifier
            .clip(shape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
                onClickLabel = if (selected) "从这一面隐藏" else "在这一面显示",
                onLongClickLabel = if (onLongClick != null) "编辑或删除字段映射" else null,
            ),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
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
