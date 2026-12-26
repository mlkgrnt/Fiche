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
import androidx.compose.material3.OutlinedButton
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
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import app.fiche.data.StudyOrder
import app.fiche.render.CardDirection
import app.fiche.render.CardLayout
import app.fiche.render.FieldRole
import app.fiche.render.FieldTarget
import app.fiche.i18n.FicheStrings
import app.fiche.i18n.LocalStrings
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class FieldEditRequest(val noteTypeId: Long, val fieldIndex: Int)

private data class FieldChipData(val key: String, val label: String, val fieldIndex: Int)

@OptIn(ExperimentalLayoutApi::class)
private val s: FicheStrings @Composable get() = LocalStrings.current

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
    val ankiLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) controller.exportAnkiPackage(uri, ui.packageName)
    }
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
            TextButton(onClick = { controller.back() }) { Text(s.back) }
            Text(
                text = s.packageSettingsTitle,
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
                                    Text(s.rename, color = colors.primary)
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = s.packageScope(displayName),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                modifier = Modifier.padding(end = 8.dp),
                            )
                            if (displayName != ui.packageName) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = s.originalName(ui.packageName),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.outline,
                                    modifier = Modifier.padding(end = 8.dp),
                                )
                            }
                        }
                    }
                }

                item { SectionLabel(s.sectionStudyOrder) }
                item {
                    Surface(color = colors.surfaceContainer, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                for (option in StudyOrder.entries) {
                                    FilterChip(
                                        selected = cfg.order == option,
                                        onClick = { controller.setPackageOrder(option) },
                                        label = { Text(s.orderLabel(option)) },
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (cfg.order == StudyOrder.SEQUENTIAL) s.orderSequentialHint else s.orderShuffledHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                    }
                }

                item { SectionLabel(s.sectionDirection) }
                item {
                    Surface(color = colors.surfaceContainer, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                for (option in CardDirection.entries) {
                                    FilterChip(
                                        selected = cfg.direction == option,
                                        onClick = { controller.setPackageDirection(option) },
                                        label = { Text(s.directionLabel(option)) },
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = s.directionHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                    }
                }

                item { SectionLabel(s.sectionFaces) }
                item {
                    Surface(color = colors.surfaceContainer, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(s.customFieldsTitle, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                                    Text(
                                        text = if (cfg.customFields) s.customFieldsOnHint else s.customFieldsOffHint,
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
                                    text = s.noMappingHint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.outline,
                                )
                            } else {
                                if (ui.noteTypes.size > 1) {
                                    Spacer(Modifier.height(10.dp))
                                    Text(s.noteTypeLabel, style = MaterialTheme.typography.labelSmall, color = colors.primary)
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
                                    text = if (ui.noteTypes.size > 1) s.layoutHeaderName(selectedType.name, selectedType.noteCount) else s.layoutHeaderFields(selectedType.fields.size, selectedType.noteCount),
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
                                            label = { Text(s.layoutLabel(layout)) },
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = s.layoutHint(mapping.layout),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                )

                                val builtIns = FieldRole.entries.mapNotNull { role ->
                                    val index = mapping.indexOfRole(role) ?: return@mapNotNull null
                                    FieldChipData(key = role.name, label = s.roleLabel(role), fieldIndex = index)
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
                                    title = s.faceFrontTitle,
                                    builtIns = builtIns,
                                    customs = customs,
                                    selected = effectiveFront,
                                    onToggle = { key -> controller.toggleFrontKey(key) },
                                    onLongPress = { index -> editingField = FieldEditRequest(selectedType.id, index) },
                                )
                                FaceCategoryGroup(
                                    title = s.faceBackTitle,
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
                                    ) { Text(s.addCustomField) }
                                }

                                if (unused.isNotEmpty()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(s.deletedFieldsLabel, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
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
                                        text = s.deletedFieldsHint,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.outline,
                                    )
                                }

                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = s.fieldsTip,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                item { SectionLabel(s.sectionBackup) }
                item {
                    Surface(color = colors.surfaceContainer, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
                                    val safe = displayName.replace(Regex("[\\\\/:*?\"<>|]"), "_").ifBlank { "fiche" }
                                    ankiLauncher.launch(safe + "-" + stamp + ".apkg")
                                },
                                shape = RoundedCornerShape(14.dp),
                            ) { Text(s.exportPackageAnkiButton) }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = s.exportAnkiHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.outline,
                            )
                        }
                    }
                }

                item { SectionLabel(s.sectionDanger) }
                item {
                    Surface(color = colors.surfaceContainer, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text(s.deletePackageTitle, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = s.deletePackageBody(displayName),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(8.dp))
                            TextButton(onClick = { confirmDelete = true }) {
                                Text(s.deletePackageButton, color = colors.error)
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
            title = { Text(s.renamePackageTitle, style = MaterialTheme.typography.headlineSmall) },
            text = {
                Column {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(s.packageNameLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = s.renameHint(ui.packageName),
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
                ) { Text(s.save) }
            },
            dismissButton = {
                Row {
                    if (displayName != ui.packageName) {
                        TextButton(
                            onClick = {
                                controller.renamePackage(ui.packageName, "")
                                renaming = false
                            },
                        ) { Text(s.restoreOriginalName) }
                    }
                    TextButton(onClick = { renaming = false }) { Text(s.cancel) }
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
            title = { Text(s.deletePackageConfirmTitle, style = MaterialTheme.typography.headlineSmall) },
            text = {
                Text(
                    text = s.deletePackageConfirmBody(displayName, deckCount, cardCount),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        controller.deletePackage(ui.packageName)
                    },
                ) { Text(s.delete, color = colors.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(s.cancel) }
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
    Text(s.builtInFieldsLabel, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
    Spacer(Modifier.height(4.dp))
    if (builtIns.isEmpty()) {
        Text(
            text = s.noBuiltInFields,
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
    Text(s.customFieldsLabel, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
    Spacer(Modifier.height(4.dp))
    if (customs.isEmpty()) {
        Text(
            text = s.noCustomFields,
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
                onClickLabel = if (selected) s.hideFromFace else s.showOnFace,
                onLongClickLabel = if (onLongClick != null) s.editFieldMappingLabel else null,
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
