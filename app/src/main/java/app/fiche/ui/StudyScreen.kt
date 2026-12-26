package app.fiche.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.fiche.render.Block
import app.fiche.render.CardLayout
import app.fiche.render.CardRenderer
import app.fiche.render.ChoiceOption
import app.fiche.render.Inline
import app.fiche.render.RenderLabels
import app.fiche.srs.IntervalPreview
import app.fiche.srs.Rating
import app.fiche.i18n.FicheStrings
import app.fiche.i18n.LocalStrings

private val s: FicheStrings @Composable get() = LocalStrings.current

@Composable
fun StudyScreen(controller: FicheController) {
    val ui = controller.study ?: return
    val colors = MaterialTheme.colorScheme
    val strings = s
    val mediaDir = controller.mediaDir
    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            .systemBarsPadding()
            .padding(horizontal = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { controller.back() }) { Text(s.studyBack) }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = ui.deckName.let { if (it.contains("::")) it.substringAfterLast("::") else it },
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (ui.loading) s.preparing else s.remaining((ui.total - ui.index).coerceAtLeast(0), ui.total),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(64.dp))
        }
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(colors.outlineVariant),
        ) {
            val fraction = if (ui.total == 0) 0f else ui.index.toFloat() / ui.total
            Box(
                Modifier
                    .fillMaxWidth(fraction.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .background(colors.primary),
            )
        }
        Spacer(Modifier.height(14.dp))

        when {
            ui.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.primary)
            }

            ui.error != null -> CenteredMessage(
                title = s.cantOpenDeckTitle,
                body = ui.error,
                actionLabel = s.backToDecks,
                onAction = { controller.back() },
            )

            ui.total == 0 -> CenteredMessage(
                title = s.noDueTitle,
                body = s.noDueBody,
                actionLabel = s.backToDecks,
                onAction = { controller.back() },
            )

            ui.finished -> CenteredMessage(
                title = s.finishedTitle,
                body = s.finishedBody(ui.reviewed),
                actionLabel = s.backToDecks,
                onAction = { controller.back() },
            )

            else -> {
                val card = ui.current
                if (card != null) {
                    val choice = if (card.content.layout == CardLayout.CHOICE) card.content.choice else null
                    val render = remember(card.cardId, ui.revealed, card.content, ui.options) {
                        RenderLabels.roleLabel = { r -> strings.roleLabel(r) }
                        CardRenderer.render(card.content, card.ord, ui.options)
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        shape = RoundedCornerShape(24.dp),
                        color = colors.surfaceContainer,
                    ) {
                        Column(
                            Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(22.dp),
                        ) {
                            if (choice != null) {
                                val stem = render.front.takeWhile { it !is Block.Choice }
                                val extras = render.back.drop(stem.size + choice.options.size)
                                BlocksView(stem, mediaDir)
                                if (stem.isNotEmpty()) Spacer(Modifier.height(12.dp))
                                Text(
                                    text = if (choice.multiple) s.choiceMultipleHint else s.choiceHint,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(8.dp))
                                for ((index, option) in choice.options.withIndex()) {
                                    ChoiceRow(
                                        option = option,
                                        selected = index in ui.choiceSelection,
                                        revealed = ui.revealed,
                                        isCorrect = index in choice.correctIndices,
                                        onClick = { controller.toggleChoice(index) },
                                        mediaDir = mediaDir,
                                    )
                                    Spacer(Modifier.height(8.dp))
                                }
                                if (ui.revealed) {
                                    val answer = choice.correctIndices.sorted().joinToString("、") { i ->
                                        choice.options.getOrNull(i)?.label ?: ""
                                    }
                                    val correct = ui.choiceCorrect == true
                                    Text(
                                        text = strings.choiceResult(correct, answer),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (correct) colors.primary else colors.error,
                                    )
                                    if (extras.isNotEmpty()) {
                                        Spacer(Modifier.height(14.dp))
                                        HorizontalDivider(color = colors.outlineVariant)
                                        Spacer(Modifier.height(14.dp))
                                        BlocksView(extras, mediaDir)
                                    }
                                }
                            } else {
                                BlocksView(render.front, mediaDir)
                                if (ui.revealed) {
                                    Spacer(Modifier.height(18.dp))
                                    HorizontalDivider(color = colors.outlineVariant)
                                    Spacer(Modifier.height(18.dp))
                                    if (render.back.isEmpty()) {
                                        Text(s.noMoreOnThisSide, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                                    } else {
                                        BlocksView(render.back, mediaDir)
                                    }
                                }
                            }
                            if (ui.revealed && card.tags.isNotEmpty()) {
                                Spacer(Modifier.height(18.dp))
                                Text(
                                    text = card.tags.joinToString("  ") { "#$it" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.outline,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    if (!ui.revealed) {
                        if (choice != null) {
                            Button(
                                onClick = { controller.submitChoice() },
                                enabled = ui.choiceSelection.isNotEmpty(),
                                modifier = Modifier.fillMaxWidth().height(54.dp),
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                Text(s.choiceSubmit, style = MaterialTheme.typography.titleMedium)
                            }
                        } else {
                            Button(
                                onClick = { controller.reveal() },
                                modifier = Modifier.fillMaxWidth().height(54.dp),
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                Text(s.showAnswer, style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            for (rating in Rating.entries) {
                                RatingButton(
                                    rating = rating,
                                    preview = ui.previews.firstOrNull { it.rating == rating },
                                    modifier = Modifier.weight(1f),
                                    onClick = { controller.rate(rating) },
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
private fun ChoiceRow(
    option: ChoiceOption,
    selected: Boolean,
    revealed: Boolean,
    isCorrect: Boolean,
    onClick: () -> Unit,
    mediaDir: java.io.File,
) {
    val colors = MaterialTheme.colorScheme
    val showCorrect = revealed && isCorrect
    val showWrong = revealed && selected && !isCorrect
    val accent = when {
        showCorrect -> colors.primary
        showWrong -> colors.error
        selected -> colors.primary
        else -> colors.outlineVariant
    }
    val container = when {
        showCorrect -> colors.primaryContainer.copy(alpha = 0.7f)
        showWrong -> colors.errorContainer.copy(alpha = 0.7f)
        selected -> colors.primaryContainer.copy(alpha = 0.4f)
        else -> colors.surfaceContainerHigh
    }
    Surface(
        onClick = onClick,
        enabled = !revealed,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = container,
        contentColor = colors.onSurface,
        border = BorderStroke(if (selected || showCorrect || showWrong) 1.5.dp else 1.dp, accent),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                color = accent.copy(alpha = 0.16f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.width(34.dp).height(34.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = option.label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (showWrong) colors.error else colors.primary,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                BlocksView(
                    listOf(Block.Paragraph(listOf(Inline.Text(option.text)))),
                    mediaDir,
                )
            }
            if (revealed) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = when {
                        showCorrect -> "✓"
                        showWrong -> "✕"
                        else -> ""
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (showWrong) colors.error else colors.primary,
                )
            }
        }
    }
}

@Composable
private fun RatingButton(
    rating: Rating,
    preview: IntervalPreview?,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val accent = ratingAccent(rating)
    val dark = isDarkScheme()
    Surface(
        onClick = onClick,
        modifier = modifier.height(62.dp),
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = if (dark) 0.22f else 0.12f),
        contentColor = accent,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(s.ratingLabel(rating), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(preview?.let { s.interval(it.intervalMs) } ?: " ", style = MaterialTheme.typography.bodySmall, color = accent.copy(alpha = 0.82f))
        }
    }
}

@Composable
private fun CenteredMessage(
    title: String,
    body: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = colors.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onAction, shape = RoundedCornerShape(14.dp)) { Text(actionLabel) }
        Spacer(Modifier.height(40.dp))
    }
}
