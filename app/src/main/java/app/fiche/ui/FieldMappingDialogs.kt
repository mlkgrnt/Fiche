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
import app.fiche.i18n.FicheStrings
import app.fiche.i18n.LocalStrings

private const val CUSTOM_OPTION = "custom"

/**
 * Compact editor for one raw field's mapping: pick a built-in role, turn it into a named custom
 * field, or delete the mapping. Selecting an occupied built-in role swaps the two fields (when
 * the current mapping is also built-in) or leaves the displaced field unused.
 */
@OptIn(ExperimentalLayoutApi::class)
private val s: FicheStrings @Composable get() = LocalStrings.current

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
                    text = if (target == FieldTarget.Unused) s.restoreField else s.editField,
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    text = s.originalField(rawName),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                Text(s.mapTo, style = MaterialTheme.typography.labelSmall, color = colors.primary)
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    OptionChip(s.customFieldOption, selected = selection == CUSTOM_OPTION) { selection = CUSTOM_OPTION }
                    for (role in FieldRole.entries) {
                        OptionChip(s.roleLabel(role), selected = selection == role.name) { selection = role.name }
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (selection == CUSTOM_OPTION) {
                    OutlinedTextField(
                        value = customName,
                        onValueChange = { customName = it },
                        label = { Text(s.displayNameLabel) },
                        supportingText = { Text(s.displayNameSupport) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    val role = FieldRole.entries.firstOrNull { it.name == selection }
                    if (role != null) {
                        Text(s.roleHint(role), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                        val other = mapping.indexOfRole(role)?.takeIf { it != fieldIndex }
                        if (other != null) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (target is FieldTarget.BuiltIn) {
                                    s.roleOccupiedSwap(s.roleLabel(role), mapping.rawName(other))
                                } else {
                                    s.roleOccupiedDisplace(s.roleLabel(role), mapping.rawName(other))
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.primary,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = s.fieldDialogFooter,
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
            ) { Text(s.save) }
        },
        dismissButton = {
            Row {
                if (target != FieldTarget.Unused) {
                    TextButton(onClick = { onApply(mapping.withoutTarget(fieldIndex)) }) {
                        Text(s.deleteMapping, color = colors.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text(s.cancel) }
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
                Text(s.addCustomTitle, style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = s.addCustomSubtitle(noteType.name, mapping.fields.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
                Text(
                    text = s.addCustomBody,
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
                    label = { Text(s.customFieldNameLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onApply(mapping.withCustom(chosen, name)) }) { Text(s.add) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        },
    )
}

@Composable
private fun currentStateLabel(mapping: FieldMapping, index: Int): String = when (val target = mapping.targetAt(index)) {
    is FieldTarget.BuiltIn -> s.currentBuiltIn(s.roleLabel(target.role))
    is FieldTarget.Custom -> s.currentCustom(mapping.customAt(index)?.label?.trim()?.ifBlank { mapping.rawName(index) } ?: mapping.rawName(index))
    FieldTarget.Unused -> s.currentUnused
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
