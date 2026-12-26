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
import app.fiche.i18n.FicheStrings
import app.fiche.i18n.LocalStrings

private val s: FicheStrings @Composable get() = LocalStrings.current

@Composable
fun ImportScreen(controller: FicheController) {
    val state = controller.importState
    val colors = MaterialTheme.colorScheme

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            .systemBarsPadding(),
    ) {
        when (state.stage) {
            ImportUi.Stage.IDLE -> Unit
            ImportUi.Stage.COPYING -> LoadingPane(s.copyingFile, state.fileName ?: "")
            ImportUi.Stage.PARSING -> LoadingPane(s.parsingFile(state.fileName ?: s.navDecks), s.parsingSubtitle)
            ImportUi.Stage.COMMITTING -> LoadingPane(s.committing, s.committingSubtitle)
            ImportUi.Stage.ERROR -> ErrorPane(
                message = state.error ?: s.unknownError,
                onBack = { controller.cancelImport() },
            )
            ImportUi.Stage.READY -> {
                val preview = state.preview
                if (preview != null) {
                    ReadyPane(controller, preview, state.mappings)
                }
            }
            ImportUi.Stage.DONE -> {
                val result = state.result
                if (result != null) DonePane(result) { controller.goHome() }
            }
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
        Text(s.importFailed, style = MaterialTheme.typography.headlineMedium, color = colors.onBackground)
        Spacer(Modifier.height(10.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
        Spacer(Modifier.height(24.dp))
        Button(onClick = onBack, shape = RoundedCornerShape(14.dp)) { Text(s.back) }
    }
}

@Composable
private fun ReadyPane(
    controller: FicheController,
    preview: ImportPreview,
    mappings: Map<Long, FieldMapping>,
) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { controller.cancelImport() }) { Text(s.cancel) }
            Text(
                text = s.importPreviewTitle,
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
                    text = s.importPreviewSection,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.primary,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            items(preview.noteTypes, key = { it.id }) { noteType ->
                val mapping = mappings[noteType.id] ?: noteType.mapping
                NoteTypeCard(noteType, mapping)
            }
            if (preview.deckNames.isNotEmpty()) {
                item {
                    Text(
                        text = s.importPreviewDecks(preview.deckNames.joinToString("  /  ")),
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
                    text = s.importCommitButton(preview.noteCount, preview.cardCount),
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
                text = s.importSummary(preview.noteCount, preview.cardCount, preview.mediaCount, formatBytes(preview.mediaBytes)),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = s.importPackageFormat(packageLabel(preview)),
                style = MaterialTheme.typography.bodySmall,
                color = colors.outline,
            )
            if (preview.hasFicheProgress) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = s.ficheProgressBadge,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.primary,
                )
            }
        }
    }
}

@Composable
private fun NoteTypeCard(noteType: NoteTypePreview, mapping: FieldMapping) {
    val colors = MaterialTheme.colorScheme
    val strings = s
    Surface(
        color = colors.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(noteType.name, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                    Text(
                        text = s.noteTypeStats(noteType.fields.size, noteType.noteCount, noteType.isCloze),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                Text(s.layoutLabel(mapping.layout), style = MaterialTheme.typography.titleSmall, color = colors.primary)
            }
            Spacer(Modifier.height(7.dp))
            Text(
                text = mapping.fields.indices.joinToString("   ") { i -> "${mapping.fields[i]}→${mapping.customAt(i)?.label?.trim()?.ifBlank { mapping.rawName(i) } ?: mapping.roleAt(i)?.let { r -> strings.roleLabel(r) } ?: mapping.rawName(i)}" },
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
            if (noteType.reusedMapping) {
                Spacer(Modifier.height(5.dp))
                Text(
                    text = s.reusedMappingHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.primary,
                )
            } else if (mapping.customFields.isNotEmpty()) {
                Spacer(Modifier.height(5.dp))
                Text(
                    text = s.customFieldsAutoHint(mapping.customFields.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.outline,
                )
            }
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
        Text(s.importDoneTitle, style = MaterialTheme.typography.headlineMedium, color = colors.onBackground)
        Spacer(Modifier.height(6.dp))
        Text(
            text = s.importDoneBody,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
        )
        Spacer(Modifier.height(20.dp))
        Surface(color = colors.surfaceContainer, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp)) {
                StatRow(s.statNotesAdded, result.notesAdded)
                StatRow(s.statNotesUpdated, result.notesUpdated)
                StatRow(s.statCardsAdded, result.cardsAdded)
                StatRow(s.statCardsSkipped, result.cardsSkipped)
                if (result.progressImported > 0) StatRow(s.statProgressImported, result.progressImported)
                if (result.reviewsAdded > 0) StatRow(s.statReviewsAdded, result.reviewsAdded)
                StatRow(s.statMediaWritten, result.mediaWritten)
                StatRow(s.statDecksTouched, result.decksTouched)
            }
        }
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onDone,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(16.dp),
        ) {
            Text(s.backToDecks, style = MaterialTheme.typography.titleMedium)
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

@Composable
private fun packageLabel(preview: ImportPreview): String = when (preview.metaVersion) {
    3 -> s.packageLabelModern(preview.schemaVersion)
    2 -> s.packageLabelLegacy(preview.schemaVersion)
    else -> s.packageLabelThirdParty(preview.schemaVersion)
}
