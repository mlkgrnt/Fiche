package app.fiche.ui

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.fiche.BuildConfig
import app.fiche.R
import app.fiche.update.Repo
import app.fiche.update.ReleaseInfo
import app.fiche.i18n.FicheStrings
import app.fiche.i18n.LocalStrings

/**
 * In-app download & update page: shows the GitHub repository, checks the latest Release, and can
 * download the release APK in-app before handing it to the system package installer.
 */
private val s: FicheStrings @Composable get() = LocalStrings.current

@Composable
fun UpdatesScreen(controller: FicheController) {
    val colors = MaterialTheme.colorScheme
    val noBrowserText = s.noBrowser
    val ui = controller.update
    val uriHandler = LocalUriHandler.current
    fun open(url: String) {
        runCatching { uriHandler.openUri(url) }.onFailure { controller.postNotice(noBrowserText) }
    }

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
                text = s.updatesTitle,
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(64.dp))
        }

        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Surface(color = colors.surfaceContainer, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(R.drawable.ic_fiche_logo),
                            contentDescription = null,
                            modifier = Modifier.size(64.dp).clip(RoundedCornerShape(18.dp)),
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Fiche", style = MaterialTheme.typography.headlineSmall, color = colors.onSurface)
                            Text(
                                text = s.currentVersion(BuildConfig.VERSION_NAME),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurfaceVariant,
                            )
                            Text(
                                text = s.androidTagline,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.outline,
                            )
                        }
                    }
                }
            }

            item { SectionLabel(s.sectionCheckUpdates) }
            item {
                Surface(color = colors.surfaceContainer, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(s.updateCheckTitle, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = s.updateCheckBody,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = { controller.checkForUpdates() },
                            enabled = !ui.checking && !ui.downloading,
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            if (ui.checking) {
                                CircularProgressIndicator(
                                    color = colors.onPrimary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(s.checkingUpdates)
                            } else {
                                Text(if (ui.checked) s.recheckUpdates else s.checkUpdates)
                            }
                        }

                        ui.error?.let { message ->
                            Spacer(Modifier.height(10.dp))
                            Text(message, style = MaterialTheme.typography.bodySmall, color = colors.error)
                        }

                        if (ui.checked && ui.error == null && !ui.hasUpdate) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = s.upToDate(BuildConfig.VERSION_NAME),
                                style = MaterialTheme.typography.bodyMedium,
                                color = successAccent(),
                            )
                        }

                        if (ui.checked && ui.error == null && ui.checkViaMirror) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = s.mirroredCheckNotice,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.outline,
                            )
                        }

                        val release = ui.release
                        if (ui.hasUpdate && release != null) {
                            Spacer(Modifier.height(14.dp))
                            ReleaseCard(
                                release = release,
                                ui = ui,
                                onDownload = { controller.downloadUpdate() },
                                onInstall = { controller.installDownloadedUpdate() },
                                onOpenRelease = { open(release.pageUrl) },
                            )
                        }
                    }
                }
            }

            item { SectionLabel(s.sectionInstallInstructions) }
            item {
                Surface(color = colors.surfaceContainer, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            text = s.installInstructionsBody,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
            }

            item { SectionLabel(s.sectionGitHubRepo) }
            item {
                Surface(color = colors.surfaceContainer, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            text = Repo.URL,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.primary,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = s.repoBody,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { open(Repo.URL) },
                                shape = RoundedCornerShape(14.dp),
                            ) { Text(s.openRepo) }
                            OutlinedButton(
                                onClick = { open(Repo.RELEASES_URL) },
                                shape = RoundedCornerShape(14.dp),
                            ) { Text(s.openReleases) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReleaseCard(
    release: ReleaseInfo,
    ui: UpdateUi,
    onDownload: () -> Unit,
    onInstall: () -> Unit,
    onOpenRelease: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.surfaceVariant, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = s.newVersionTitle(release.version),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.primary,
                    )
                    if (release.title.isNotBlank() && release.title != release.tag) {
                        Text(release.title, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                    if (release.publishedAt.isNotBlank()) {
                        Text(
                            text = s.publishedLine(release.publishedAt, BuildConfig.VERSION_NAME),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.outline,
                        )
                    }
                }
            }
            if (release.notes.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = notesPreview(release.notes),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurface,
                    maxLines = 12,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val apkUrl = release.apkUrl
            if (apkUrl == null) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = s.noApkAsset,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            } else {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = (release.apkName ?: s.fallbackApkName) +
                        if (release.apkSize > 0) " · ${formatSize(release.apkSize)}" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                val downloaded = ui.downloaded?.takeIf { it.version == release.version }
                when {
                    ui.downloading -> {
                        LinearProgressIndicator(
                            progress = { ui.progress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = s.downloadingPercent((ui.progress.coerceIn(0f, 1f) * 100).toInt()),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }

                    downloaded != null -> {
                        Text(
                            text = s.downloadedReady(formatSize(downloaded.size), downloaded.viaMirror),
                            style = MaterialTheme.typography.bodySmall,
                            color = successAccent(),
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = onInstall, shape = RoundedCornerShape(14.dp)) { Text(s.installUpdate) }
                            OutlinedButton(onClick = onDownload, shape = RoundedCornerShape(14.dp)) { Text(s.redownload) }
                        }
                    }

                    else -> {
                        if (ui.downloadError != null) {
                            Text(
                                text = ui.downloadError,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.error,
                            )
                            Spacer(Modifier.height(6.dp))
                        }
                        Button(onClick = onDownload, shape = RoundedCornerShape(14.dp)) {
                            Text(if (ui.downloadError != null) s.retryDownloadApk else s.downloadApkInApp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            TextButton(onClick = onOpenRelease) { Text(s.openReleaseFullNotes) }
        }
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

private fun formatSize(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "%.1f KB".format(bytes / 1024.0)
    else -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
}

/** Strips the most common Markdown markers from a GitHub release body and caps its length. */
private fun notesPreview(raw: String, maxChars: Int = 700): String {
    val heading = Regex("^#{1,6}\\s*")
    val bullet = Regex("^[-*+]\\s+")
    val link = Regex("\\[([^\\]]+)]\\([^)]+\\)")
    val cleaned = raw.lineSequence()
        .map { line ->
            line.trim()
                .replace(heading, "")
                .replace(bullet, "· ")
                .replace(link, "$1")
                .replace("**", "")
                .replace("__", "")
                .replace("`", "")
        }
        .joinToString("\n")
        .replace(Regex("\n{3,}"), "\n\n")
        .trim()
    return if (cleaned.length <= maxChars) cleaned else cleaned.take(maxChars).trimEnd() + "\n…"
}
