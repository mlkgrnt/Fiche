package app.fiche.ui

import android.graphics.BitmapFactory
import android.media.MediaPlayer
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.fiche.render.AnkiHtml
import app.fiche.render.Block
import app.fiche.render.Inline
import app.fiche.ui.theme.LocalCardTypography
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import app.fiche.i18n.FicheStrings
import app.fiche.i18n.LocalStrings

/** Renders a list of renderer [Block]s with native Compose primitives. */
private val s: FicheStrings @Composable get() = LocalStrings.current

@Composable
fun BlocksView(blocks: List<Block>, mediaDir: File, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (block in blocks) BlockView(block, mediaDir)
    }
}

@Composable
private fun BlockView(block: Block, mediaDir: File) {
    val colors = MaterialTheme.colorScheme
    when (block) {
        is Block.Paragraph -> Text(
            text = inlinesToAnnotated(block.inlines),
            style = LocalCardTypography.current.bodyLarge.copy(fontSize = 17.sp, lineHeight = 27.sp),
            color = colors.onSurface,
        )

        is Block.Heading -> {
            val style: TextStyle = when (block.level) {
                1 -> LocalCardTypography.current.headlineLarge
                2 -> LocalCardTypography.current.headlineSmall
                else -> LocalCardTypography.current.titleLarge
            }
            Text(text = inlinesToAnnotated(block.inlines), style = style, color = colors.onSurface)
        }

        is Block.Meta -> Text(
            text = inlinesToAnnotated(block.inlines),
            style = LocalCardTypography.current.bodyMedium.copy(fontStyle = FontStyle.Italic, fontSize = 15.sp),
            color = colors.onSurfaceVariant,
        )

        is Block.ListBlock -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            block.items.forEachIndexed { index, item ->
                Row(Modifier.fillMaxWidth()) {
                    Text(
                        text = if (block.ordered) "${index + 1}." else "•",
                        style = LocalCardTypography.current.bodyLarge.copy(fontSize = 17.sp, lineHeight = 27.sp),
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.width(24.dp),
                    )
                    BlocksView(item, mediaDir, Modifier.weight(1f))
                }
            }
        }

        is Block.Quote -> Row(Modifier.fillMaxWidth()) {
            Box(
                Modifier
                    .padding(top = 2.dp, bottom = 2.dp)
                    .width(3.dp)
                    .height(22.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(colors.primary.copy(alpha = 0.55f))
            )
            Spacer(Modifier.width(12.dp))
            BlocksView(block.blocks, mediaDir, Modifier.weight(1f))
        }

        is Block.Code -> Surface(color = colors.surfaceVariant, shape = RoundedCornerShape(10.dp)) {
            Text(
                text = block.text,
                style = LocalCardTypography.current.bodyMedium.copy(fontFamily = FontFamily.Monospace, fontSize = 13.sp, lineHeight = 20.sp),
                color = colors.onSurface,
                modifier = Modifier.padding(12.dp),
            )
        }

        is Block.Image -> MediaImage(block.src, block.alt, mediaDir)

        is Block.Audio -> AudioChip(block.name, mediaDir)

        is Block.Section -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = block.label.uppercase(),
                style = LocalCardTypography.current.labelSmall,
                color = colors.primary,
            )
            BlocksView(block.blocks, mediaDir)
        }

        is Block.Choice -> {
            val correct = block.correct
            val accent = when (correct) {
                true -> colors.primary
                false -> colors.error
                null -> colors.outlineVariant
            }
            Surface(
                color = when (correct) {
                    true -> colors.primaryContainer.copy(alpha = 0.55f)
                    false -> colors.errorContainer.copy(alpha = 0.55f)
                    null -> colors.surfaceContainerHigh
                },
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, accent.copy(alpha = if (correct == null) 0.6f else 0.9f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(color = accent.copy(alpha = 0.16f), shape = CircleShape, modifier = Modifier.size(28.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = block.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (correct == null) colors.primary else accent,
                            )
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.weight(1f)) {
                        BlocksView(block.blocks, mediaDir)
                    }
                    if (correct != null) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (correct) "✓" else "✕",
                            style = MaterialTheme.typography.titleMedium,
                            color = accent,
                        )
                    }
                }
            }
        }

        Block.Divider -> HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(vertical = 4.dp))
    }
}

/** Builds the styled text for one inline run list; cloze blanks/reveals get their own spans. */
@Composable
fun inlinesToAnnotated(inlines: List<Inline>): AnnotatedString {
    val colors = MaterialTheme.colorScheme
    return buildAnnotatedString {
        for (inline in inlines) {
            when (inline) {
                is Inline.Text -> {
                    val decorations = listOfNotNull(
                        TextDecoration.Underline.takeIf { inline.underline },
                        TextDecoration.LineThrough.takeIf { inline.strike },
                    )
                    val style = SpanStyle(
                        fontWeight = if (inline.bold) FontWeight.Bold else null,
                        fontStyle = if (inline.italic) FontStyle.Italic else null,
                        textDecoration = if (decorations.isEmpty()) null else TextDecoration.combine(decorations),
                        fontFamily = if (inline.code) FontFamily.Monospace else null,
                        fontSize = if (inline.code) 15.sp else androidx.compose.ui.unit.TextUnit.Unspecified,
                        background = if (inline.cloze) colors.primaryContainer else Color.Unspecified,
                        color = if (inline.cloze) colors.onPrimaryContainer else Color.Unspecified,
                    )
                    withStyle(style) { append(inline.text) }
                }

                is Inline.ClozeBlank -> {
                    val label = inline.hint?.let { "[$it]" } ?: "[…]"
                    withStyle(
                        SpanStyle(
                            color = colors.primary,
                            background = colors.surfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                        )
                    ) { append(label) }
                }

                Inline.Break -> append("\n")
            }
        }
    }
}

@Composable
fun MediaImage(src: String, alt: String?, mediaDir: File) {
    val colors = MaterialTheme.colorScheme
    val remote = AnkiHtml.isRemote(src)
    val fileName = AnkiHtml.mediaName(src)
    val file = remember(src, mediaDir) { File(mediaDir, fileName) }
    var bitmap by remember(src, mediaDir) { mutableStateOf<ImageBitmap?>(null) }
    var loaded by remember(src, mediaDir) { mutableStateOf(false) }
    LaunchedEffect(src, mediaDir) {
        bitmap = if (remote) null else withContext(Dispatchers.IO) {
            runCatching {
                if (file.isFile) BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() else null
            }.getOrNull()
        }
        loaded = true
    }

    val image = bitmap
    if (image != null) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val ratio = image.width.toFloat() / image.height.toFloat().coerceAtLeast(1f)
            val height = minOf(maxWidth / ratio, 320.dp)
            Image(
                bitmap = image,
                contentDescription = alt ?: fileName,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(height)
                    .clip(RoundedCornerShape(14.dp)),
            )
        }
    } else if (loaded) {
        Surface(color = colors.surfaceVariant, shape = RoundedCornerShape(10.dp)) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                Text(
                    text = if (remote) s.imageRemoteMissing else s.imageMissing,
                    style = LocalCardTypography.current.labelSmall,
                    color = colors.onSurfaceVariant,
                )
                Text(
                    text = if (remote) src.take(80) else fileName,
                    style = LocalCardTypography.current.bodySmall,
                    color = colors.onSurface,
                )
            }
        }
    }
}

@Composable
fun AudioChip(name: String, mediaDir: File) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val fileName = AnkiHtml.mediaName(name)
    val file = remember(name, mediaDir) { File(mediaDir, fileName) }
    var playing by remember { mutableStateOf(false) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    DisposableEffect(Unit) {
        onDispose {
            runCatching { player?.release() }
            player = null
        }
    }
    val missing = !file.isFile
    Surface(color = colors.surfaceVariant, shape = RoundedCornerShape(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 6.dp, end = 12.dp)) {
            TextButton(
                enabled = !missing,
                onClick = {
                    if (playing) {
                        runCatching { player?.release() }
                        player = null
                        playing = false
                    } else {
                        runCatching { player?.release() }
                        val mp = MediaPlayer()
                        try {
                            mp.setDataSource(context, android.net.Uri.fromFile(file))
                            mp.prepare()
                            mp.start()
                            mp.setOnCompletionListener { playing = false }
                            player = mp
                            playing = true
                        } catch (t: Throwable) {
                            runCatching { mp.release() }
                            playing = false
                        }
                    }
                },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(if (playing) s.audioStop else s.audioPlay, color = if (missing) colors.outline else colors.primary)
            }
            Text(
                text = if (missing) s.audioMissing(fileName) else fileName,
                style = LocalCardTypography.current.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
    }
}
