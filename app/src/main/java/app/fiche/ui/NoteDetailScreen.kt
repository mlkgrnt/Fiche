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
import app.fiche.render.RenderLabels
import java.io.File
import java.util.Locale
import app.fiche.i18n.FicheStrings
import app.fiche.i18n.LocalStrings

/**
 * Read-only preview of one note from the card library: every card rendered with the package's
 * current front/back options, plus its schedule state. No editing, deleting or resetting here —
 * the library only searches and browses.
 */
private val s: FicheStrings @Composable get() = LocalStrings.current

@Composable
fun NoteDetailScreen(controller: FicheController) {
    val ui = controller.noteDetail ?: return
    val colors = MaterialTheme.colorScheme
    val strings = s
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
            TextButton(onClick = { controller.back() }) { Text(s.back) }
            Text(
                text = s.noteDetailTitle,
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
                Text(ui.error ?: s.noteMissing, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                Spacer(Modifier.height(16.dp))
                Button(onClick = { controller.back() }) { Text(s.back) }
            }

            else -> LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Column(Modifier.padding(horizontal = 4.dp)) {
                        Text(
                            text = s.readOnlyHeader(note.noteType, s.layoutLabel(note.layout)),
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
                            RenderLabels.roleLabel = { r -> strings.roleLabel(r) }
                            CardRenderer.render(note.content, -1, ui.options)
                        }
                        CardPreviewCard(
                            title = s.cardPreviewTitle,
                            stateText = null,
                            render = render,
                            mediaDir = mediaDir,
                        )
                    }
                } else {
                    items(ui.cards, key = { it.id }) { card ->
                        val render = remember(card.id, note.id, note.content, ui.options) {
                            RenderLabels.roleLabel = { r -> strings.roleLabel(r) }
                            CardRenderer.render(
                                note.content,
                                if (note.layout == CardLayout.CLOZE) card.ord else -1,
                                ui.options,
                            )
                        }
                        CardPreviewCard(
                            title = if (note.layout == CardLayout.CLOZE) s.clozeCardTitle(card.ord) else s.cardOrdTitle(card.ord),
                            stateText = cardStateText(card),
                            render = render,
                            mediaDir = mediaDir,
                        )
                    }
                }
                item {
                    Text(
                        text = s.noteDetailFooter,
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
            Text(s.faceFront, style = MaterialTheme.typography.labelSmall, color = colors.primary)
            Spacer(Modifier.height(6.dp))
            BlocksView(render.front, mediaDir)
            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = colors.outlineVariant)
            Spacer(Modifier.height(14.dp))
            Text(s.faceBack, style = MaterialTheme.typography.labelSmall, color = colors.primary)
            Spacer(Modifier.height(6.dp))
            if (render.back.isEmpty()) {
                Text(s.noMoreOnThisSide, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            } else {
                BlocksView(render.back, mediaDir)
            }
        }
    }
}

@Composable
private fun cardStateText(card: CardRecord): String {
    val srs = card.srs
    val state = when {
        card.suspended -> s.cardSuspended
        srs.stability == null -> s.cardNew
        srs.state == CardState.LEARNING -> s.cardLearning
        srs.state == CardState.RELEARNING -> s.cardRelearning
        else -> s.cardReviewing(String.format(Locale.US, "%.1f", srs.stability))
    }
    return state + if (srs.reps > 0) s.cardReps(srs.reps) else ""
}
