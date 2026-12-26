package app.fiche.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.fiche.data.DeckSummary
import app.fiche.data.NoteRow
import app.fiche.data.groupByPackage
import app.fiche.render.AnkiHtml
import app.fiche.i18n.FicheStrings
import app.fiche.i18n.LocalStrings

private val s: FicheStrings @Composable get() = LocalStrings.current

@Composable
fun BrowseScreen(controller: FicheController) {
    val ui = controller.browse
    val colors = MaterialTheme.colorScheme
    val aliases = controller.packageAliases
    val searching = ui.query.isNotBlank()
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
                text = s.cardLibrary,
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(72.dp))
        }
        OutlinedTextField(
            value = ui.query,
            onValueChange = { controller.setBrowseQuery(it) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            placeholder = { Text(s.searchPlaceholder) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            textStyle = MaterialTheme.typography.bodyMedium,
        )
        if (ui.packages.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = ui.selectedPackage == null,
                    onClick = { controller.selectBrowsePackage(null) },
                    label = { Text(s.allPackages) },
                )
                for (pkg in ui.packages) {
                    FilterChip(
                        selected = ui.selectedPackage == pkg,
                        onClick = { controller.selectBrowsePackage(pkg) },
                        label = { Text(aliases[pkg] ?: pkg) },
                    )
                }
            }
        }
        if (searching) {
            SearchResults(controller, ui, colors)
        } else {
            DeckBrowser(controller, ui, colors, aliases)
        }
    }
}

@Composable
private fun ColumnScope.SearchResults(controller: FicheController, ui: BrowseUi, colors: androidx.compose.material3.ColorScheme) {
    Text(
        text = s.matchCount(ui.searchResults.size),
        style = MaterialTheme.typography.bodySmall,
        color = colors.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
    )
    when {
        ui.loading -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = colors.primary)
        }

        ui.searchResults.isEmpty() -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            Text(s.noMatchedNotes, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }

        else -> LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(ui.searchResults, key = { it.id }) { note ->
                NoteRowCard(note) { controller.openNoteDetail(note.id) }
            }
        }
    }
}

@Composable
private fun ColumnScope.DeckBrowser(
    controller: FicheController,
    ui: BrowseUi,
    colors: androidx.compose.material3.ColorScheme,
    aliases: Map<String, String>,
) {
    when {
        ui.loading -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = colors.primary)
        }

        ui.decks.isEmpty() -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            Text(s.browseEmptyDecks, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }

        else -> LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (group in groupByPackage(ui.decks)) {
                val decks = group.allDecks
                val multiDeck = decks.size > 1
                if (multiDeck) {
                    item(key = "pkg-${group.name}") {
                        Text(
                            text = s.browsePackageHeading(aliases[group.name] ?: group.name, decks.size),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.primary,
                            modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 2.dp),
                        )
                    }
                }
                for (deck in decks) {
                    val expanded = deck.id in ui.expandedDecks
                    val loadingDeck = deck.id in ui.loadingDecks
                    val notes = ui.notesByDeck[deck.id]
                    item(key = "deck-${deck.id}") {
                        DeckFolderRow(
                            deck = deck,
                            alias = aliases[group.name],
                            bareName = multiDeck,
                            expanded = expanded,
                            loading = loadingDeck,
                            count = if (expanded) notes?.size else null,
                            onClick = { controller.toggleBrowseDeck(deck.id) },
                        )
                    }
                    if (expanded) {
                        if (loadingDeck || notes == null) {
                            item(key = "deck-loading-${deck.id}") {
                                Text(
                                    text = s.loadingLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 16.dp, top = 2.dp, bottom = 4.dp),
                                )
                            }
                        } else if (notes.isEmpty()) {
                            item(key = "deck-empty-${deck.id}") {
                                Text(
                                    text = s.deckHasNoNotes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 16.dp, top = 2.dp, bottom = 4.dp),
                                )
                            }
                        } else {
                            items(notes, key = { "note-${deck.id}-${it.id}" }) { note ->
                                NoteRowCard(note, modifier = Modifier.padding(start = 12.dp)) {
                                    controller.openNoteDetail(note.id)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeckFolderRow(
    deck: DeckSummary,
    alias: String?,
    bareName: Boolean,
    expanded: Boolean,
    loading: Boolean,
    count: Int?,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val title = if (bareName) deck.leafName else (alias ?: deck.name)
    val parentLabel = if (bareName) {
        deck.pathInPackage?.substringBeforeLast("::", missingDelimiterValue = "")?.ifEmpty { null }
    } else null
    Surface(
        color = colors.surfaceContainerHigh,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                if (parentLabel != null) {
                    Text(
                        text = parentLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.outline,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = s.browseDeckStats(deck.total, count, deck.due),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (loading) "…" else if (expanded) "▾" else "▸",
                style = MaterialTheme.typography.titleMedium,
                color = colors.primary,
            )
        }
    }
}

@Composable
private fun NoteRowCard(note: NoteRow, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val c = note.content
    val title = AnkiHtml.plainText(c.word).ifBlank { AnkiHtml.plainText(c.definition) }
        .ifBlank { c.extras.firstOrNull()?.let { AnkiHtml.plainText(it.value) }.orEmpty() }
        .ifBlank { s.emptyContent }
    val subtitle = AnkiHtml.plainText(c.definition)
    Surface(
        onClick = onClick,
        color = colors.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${s.layoutLabel(c.layout)} · ${note.noteType}" +
                    if (note.tags.isNotEmpty()) " · " + note.tags.joinToString(" ") { "#$it" } else "",
                style = MaterialTheme.typography.labelSmall,
                color = colors.outline,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
