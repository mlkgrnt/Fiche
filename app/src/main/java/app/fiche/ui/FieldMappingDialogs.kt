package app.fiche.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.fiche.data.NoteTypeRecord
import app.fiche.render.FieldMapping
import app.fiche.render.FieldRole
import app.fiche.render.FieldTarget

private const val CUSTOM_OPTION = "custom"

/**
 * Compact editor for one raw field's mapping: pick a built-in role, turn it into a named custom
 * field, or delete the mapping. Selecting an occupied built-in role swaps the two fields (when
 * the current mapping is also built-in) or leaves the displaced field unused.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FieldEditDialog(
    noteType: NoteTypeRecord,
    fieldIndex: Int,
    onDismiss: () -> Unit,
    onApply: (FieldMapping) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val mapping = noteType.mapping
    val target = mapping.targetAt(fieldIndex)
    val rawName = mapping.rawName(fieldIndex)
    var selection by remember(noteType.id, fieldIndex, mapping) {
        mutableStateOf(
            when (target) {
                is FieldTarget.BuiltIn -> target.role.name
                else -> CUSTOM_OPTION
            }
        )
    }
    var customName by remember(noteType.id, fieldIndex, mapping) {
        mutableStateOf(
            mapping.customAt(fieldIndex)?.label?.trim().orEmpty().ifEmpty { rawName }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = if (target == FieldTarget.Unused) "恢复字段" else "编辑字段",
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    text = "原始字段「$rawName」",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                Text("映射为", style = MaterialTheme.typography.labelSmall, color = colors.primary)
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    OptionChip("自定义字段", selected = selection == CUSTOM_OPTION) { selection = CUSTOM_OPTION }
                    for (role in FieldRole.entries) {
                        OptionChip(role.label, selected = selection == role.name) { selection = role.name }
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (selection == CUSTOM_OPTION) {
                    OutlinedTextField(
                        value = customName,
                        onValueChange = { customName = it },
                        label = { Text("显示名称") },
                        supportingText = { Text("作为卡片上的小标题显示；留空则用原始字段名。") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    val role = FieldRole.entries.firstOrNull { it.name == selection }
                    if (role != null) {
                        Text(role.hint, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                        val other = mapping.indexOfRole(role)?.takeIf { it != fieldIndex }
                        if (other != null) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (target is FieldTarget.BuiltIn) {
                                    "「${role.label}」当前映射自「${mapping.rawName(other)}」，保存后两个字段互换映射。"
                                } else {
                                    "「${role.label}」当前映射自「${mapping.rawName(other)}」，保存后它会变为未使用。"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.primary,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "内置字段按应用内置的分类排版（词条、释义等有固定位置）；自定义字段会以「显示名称」作为小标题独立成段。",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.outline,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val next = if (selection == CUSTOM_OPTION) {
                        mapping.withCustom(fieldIndex, customName)
                    } else {
                        FieldRole.entries.firstOrNull { it.name == selection }
                            ?.let { mapping.withBuiltIn(fieldIndex, it) }
                            ?: mapping
                    }
                    onApply(next)
                },
            ) { Text("保存") }
        },
        dismissButton = {
            Row {
                if (target != FieldTarget.Unused) {
                    TextButton(onClick = { onApply(mapping.withoutTarget(fieldIndex)) }) {
                        Text("删除映射", color = colors.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        },
    )
}

/**
 * Creates (or renames) a custom field for one raw field. Lists every raw field with its current
 * mapping so unused fields can be restored and built-in fields converted.
 */
@Composable
fun AddCustomFieldDialog(
    noteType: NoteTypeRecord,
    onDismiss: () -> Unit,
    onApply: (FieldMapping) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val mapping = noteType.mapping
    val initialIndex = remember(noteType.id, mapping) {
        mapping.fields.indices.firstOrNull { mapping.targetAt(it) == FieldTarget.Unused } ?: 0
    }
    var chosen by remember(noteType.id, mapping) { mutableStateOf(initialIndex) }
    var name by remember(noteType.id, mapping) {
        mutableStateOf(mapping.customAt(initialIndex)?.label?.trim().orEmpty().ifEmpty { mapping.rawName(initialIndex) })
    }
    fun choose(index: Int) {
        chosen = index
        name = mapping.customAt(index)?.label?.trim().orEmpty().ifEmpty { mapping.rawName(index) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("新增自定义字段", style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "${noteType.name} · ${mapping.fields.size} 个原始字段",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
                Text(
                    text = "选择一个原始字段，把它作为独立的「自定义字段」显示。若该字段当前已映射到内置字段或其他位置，会改为自定义字段并替换原映射。",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                for (index in mapping.fields.indices) {
                    val selected = index == chosen
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { choose(index) }
                            .padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = selected, onClick = { choose(index) })
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = mapping.rawName(index),
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.onSurface,
                            )
                            Text(
                                text = currentStateLabel(mapping, index),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (selected) colors.primary else colors.onSurfaceVariant,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("自定义字段名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onApply(mapping.withCustom(chosen, name)) }) { Text("添加") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

private fun currentStateLabel(mapping: FieldMapping, index: Int): String = when (val target = mapping.targetAt(index)) {
    is FieldTarget.BuiltIn -> "当前：内置字段 · ${target.role.label}"
    is FieldTarget.Custom -> "当前：自定义字段 · ${mapping.displayLabel(index)}"
    FieldTarget.Unused -> "当前：未使用（已删除）"
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OptionChip(label: String, selected: Boolean, onClick: () -> Unit) {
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
        modifier = Modifier.clip(shape).combinedClickable(onClick = onClick),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}
