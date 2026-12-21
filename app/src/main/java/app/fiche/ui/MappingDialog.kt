package app.fiche.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.fiche.render.AnkiHtml
import app.fiche.render.CardLayout
import app.fiche.render.CustomField
import app.fiche.render.FieldMapping
import app.fiche.render.FieldRole

/**
 * Editor for how fields of an Anki note type map onto Fiche's categories and [CardLayout].
 * Shared by the import wizard and the per-package mapping screen.
 *
 * - Built-in categories (词条 … 附加) are provided by the app: they cannot be deleted but can be
 *   disabled for this note type.
 * - 附加 can be split into any number of user-named custom fields, either from the per-field
 *   dropdown ("新建自定义字段") or from the custom field list below.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MappingEditorDialog(
    title: String,
    subtitle: String,
    fields: List<String>,
    mapping: FieldMapping,
    onChange: (FieldMapping) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    confirmLabel: String = "完成",
    dismissLabel: String? = null,
    sampleFields: List<String>? = null,
    footerHint: String? = null,
) {
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(title, style = MaterialTheme.typography.headlineSmall, color = colors.onSurface)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        },
        text = {
            Column(
                Modifier
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text("版式", style = MaterialTheme.typography.labelSmall, color = colors.primary)
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    for (layout in CardLayout.entries) {
                        FilterChip(
                            selected = mapping.layout == layout,
                            onClick = { onChange(mapping.withLayout(layout)) },
                            label = { Text(layout.label) },
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(mapping.layout.hint, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)

                Spacer(Modifier.height(16.dp))
                Text("字段映射", style = MaterialTheme.typography.labelSmall, color = colors.primary)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "为每个原始字段选择分类：可选内置分类、已有自定义字段，或直接新建一个以字段名命名的自定义字段。",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
                fields.forEachIndexed { index, field ->
                    val sample = sampleFields?.getOrNull(index)?.let { AnkiHtml.plainText(it) }?.take(48).orEmpty()
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = field.ifBlank { "字段 ${index + 1}" },
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.onSurface,
                            )
                            if (sample.isNotEmpty()) {
                                Text(
                                    text = sample,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        MappingDropdown(
                            mapping = mapping,
                            index = index,
                            fieldName = field.ifBlank { "字段 ${index + 1}" },
                            onChange = onChange,
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text("内置分类", style = MaterialTheme.typography.labelSmall, color = colors.primary)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "应用内置的 ${FieldRole.entries.size} 个分类固定提供、不能删除；点按可禁用或重新启用。禁用后即使字段仍映射到它，也不会显示在卡片上。",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                ) {
                    for (role in FieldRole.entries) {
                        val enabled = role !in mapping.disabledRoles
                        FilterChip(
                            selected = enabled,
                            onClick = { onChange(mapping.withRoleDisabled(role, enabled)) },
                            label = { Text(role.label) },
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("自定义字段", style = MaterialTheme.typography.labelSmall, color = colors.primary)
                        Text(
                            text = "把「附加」拆成多个自己命名的分类，各自成段、可分别开关。",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = {
                        val label = nextCustomLabel(mapping)
                        val id = mapping.newCustomFieldId()
                        onChange(mapping.withAddedCustomField(label, id))
                    }) { Text("＋ 新建字段") }
                }
                if (mapping.customFields.isEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "还没有自定义字段。可以在上面的字段下拉菜单里新建，或点「＋ 新建字段」后手动命名。",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.outline,
                    )
                } else {
                    mapping.customFields.forEach { field ->
                        key(field.id) {
                            CustomFieldEditor(
                                field = field,
                                enabled = field.id !in mapping.disabledCustomIds,
                                usedBy = mapping.fields.indices
                                    .filter { mapping.customIds.getOrNull(it) == field.id }
                                    .joinToString("、") { fields.getOrElse(it) { "字段 ${it + 1}" } },
                                onLabelChange = { onChange(mapping.withCustomFieldLabel(field.id, it)) },
                                onToggleEnabled = { enabled ->
                                    onChange(mapping.withCustomDisabled(field.id, !enabled))
                                },
                                onDelete = { onChange(mapping.withoutCustomField(field.id)) },
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    text = footerHint ?: DEFAULT_MAPPING_HINT,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(confirmLabel) }
        },
        dismissButton = if (dismissLabel != null) {
            { TextButton(onClick = onDismiss) { Text(dismissLabel) } }
        } else {
            null
        },
    )
}

const val DEFAULT_MAPPING_HINT: String =
    "内置分类由应用固定提供，不能删除但可以禁用。同一个固定角色（词条、释义、翻译、例句、读音、图片）只落在一个字段上，重复指定会互换；其他内置分类与自定义字段可以重复使用。自定义字段改名或删除后点「应用映射」，会按原始字段重写这类笔记的正文，卡片与复习进度不变。"

@Composable
private fun CustomFieldEditor(
    field: CustomField,
    enabled: Boolean,
    usedBy: String,
    onLabelChange: (String) -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
    ) {
        OutlinedTextField(
            value = field.label,
            onValueChange = onLabelChange,
            label = { Text("自定义字段名称") },
            placeholder = { Text("自定义字段", style = MaterialTheme.typography.bodyMedium) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            textStyle = MaterialTheme.typography.bodyMedium,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (usedBy.isNotEmpty()) "已映射：$usedBy" else "尚未映射到字段",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text("显示", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            Switch(checked = enabled, onCheckedChange = onToggleEnabled)
            TextButton(onClick = onDelete) { Text("删除", color = colors.error) }
        }
    }
}

@Composable
private fun MappingDropdown(
    mapping: FieldMapping,
    index: Int,
    fieldName: String,
    onChange: (FieldMapping) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var expanded by remember { mutableStateOf(false) }
    val currentCustom = mapping.customAt(index)
    val currentRole = mapping.roleAt(index)
    val mapped = currentCustom != null || currentRole != FieldRole.EXTRA
    Box {
        FilterChip(
            selected = mapped,
            onClick = { expanded = true },
            label = { Text(mapping.displayLabel(index)) },
            trailingIcon = {
                Text("▾", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            },
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            for (option in FieldRole.entries) {
                val selected = currentCustom == null && currentRole == option
                val disabled = option in mapping.disabledRoles
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(
                                text = option.label + if (disabled) "（已禁用）" else "",
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (selected) colors.primary else colors.onSurface,
                            )
                            if (option.hint.isNotEmpty()) {
                                Text(
                                    text = option.hint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                )
                            }
                        }
                    },
                    leadingIcon = {
                        Text(
                            text = if (selected) "✓" else " ",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.primary,
                        )
                    },
                    onClick = {
                        expanded = false
                        onChange(mapping.withRole(index, option))
                    },
                )
            }
            HorizontalDivider(color = colors.outlineVariant)
            Text(
                text = "自定义字段",
                style = MaterialTheme.typography.labelSmall,
                color = colors.primary,
                modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 2.dp),
            )
            for (custom in mapping.customFields) {
                val selected = currentCustom?.id == custom.id
                val disabled = custom.id in mapping.disabledCustomIds
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(
                                text = custom.label.trim().ifEmpty { "自定义字段" } + if (disabled) "（已禁用）" else "",
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (selected) colors.primary else colors.onSurface,
                            )
                            Text(
                                text = "自定义字段 · 独立成段",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                    },
                    leadingIcon = {
                        Text(
                            text = if (selected) "✓" else " ",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.primary,
                        )
                    },
                    onClick = {
                        expanded = false
                        onChange(mapping.withCustom(index, custom.id))
                    },
                )
            }
            val existing = mapping.customFields.firstOrNull { it.label.trim() == fieldName.trim() }
            val createLabel = if (existing != null) "使用自定义字段「${existing.label.ifBlank { "自定义字段" }}」" else "＋ 新建自定义字段「$fieldName」"
            DropdownMenuItem(
                text = {
                    Text(
                        text = createLabel,
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.primary,
                    )
                },
                onClick = {
                    expanded = false
                    if (existing != null) {
                        onChange(mapping.withCustom(index, existing.id))
                    } else {
                        val id = mapping.newCustomFieldId()
                        onChange(mapping.withAddedCustomField(fieldName, id).withCustom(index, id))
                    }
                },
            )
        }
    }
}

private fun nextCustomLabel(mapping: FieldMapping): String {
    val used = mapping.customFields.mapTo(HashSet()) { it.label.trim() }
    return generateSequence(1) { it + 1 }
        .map { n -> if (n == 1) "新字段" else "新字段 $n" }
        .first { it !in used }
}
