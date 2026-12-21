package app.fiche.update

import app.fiche.i18n.ZhStrings
import kotlinx.coroutines.CancellationException
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

/** GitHub repository the app checks for updates; shown on the in-app download & update page. */
object Repo {
    const val OWNER = "mlkgrnt"
    const val NAME = "Fiche"
    const val URL = "https://github.com/$OWNER/$NAME"
    const val RELEASES_URL = "$URL/releases"
    const val LATEST_API = "https://api.github.com/repos/$OWNER/$NAME/releases/latest"
}

/**
 * Public GitHub reverse proxies used as a fallback when GitHub is unreachable or rate-limited.
 * They are tried in order; the original GitHub URL is kept intact after the prefix.
 */
object Mirrors {
    val PREFIXES: List<String> = listOf(
        "https://gh-proxy.org/",
        "https://gh-proxy.com/",
        "https://ghfile.geekertao.top/",
    )

    fun proxied(prefix: String, url: String): String = prefix.trimEnd('/') + "/" + url
}

/** Latest published GitHub release, reduced to what the update page needs. */
data class ReleaseInfo(
    val tag: String,
    /** [tag] without a leading `v`, used for version comparison. */
    val version: String,
    val title: String,
    val notes: String,
    val pageUrl: String,
    val publishedAt: String,
    val apkName: String?,
    val apkUrl: String?,
    val apkSize: Long,
)

/** Result of an update check; [viaMirror] is true when GitHub failed and a mirror answered. */
data class UpdateCheck(
    val release: ReleaseInfo,
    val hasUpdate: Boolean,
    val viaMirror: Boolean = false,
)

/** Result of an APK download; [viaMirror] is true when a mirror served the file. */
data class DownloadResult(
    val size: Long,
    val viaMirror: Boolean = false,
)

/** Thrown when GitHub (or a mirror) answers 404: the repository has no published release. */
private class NoReleaseException : Exception()

/** One update source failed in a way worth retrying on the next source. */
private class SourceException(message: String) : Exception(message)

/**
 * Minimal GitHub Releases client for the in-app update check and APK download. Uses plain
 * [HttpURLConnection] (no third-party HTTP stack). Direct GitHub access is tried first; when
 * that fails (timeout, DNS, HTTP error, rate limit, unparsable body) the request is retried
 * through [Mirrors] in order. Only GitHub and those mirrors are ever contacted, and only when
 * the user taps "检查更新" / "下载".
 */
/** Error messages raised by the update client; implemented by the app's language packs. */
interface UpdateTexts {
    val repoNoRelease: String
    val parseResponseFailed: String
    val githubRateLimited: String
    val unknownError: String
    val networkTimeout: String
    val networkUnknownHost: String
    val networkRefused: String
    fun checkFailedAllSources(reason: String): String
    fun downloadFailedAllSources(reason: String): String
    fun downloadHttpFailed(code: Int): String
    fun downloadIncomplete(read: Long, total: Long): String
}

object Updater {

    /** Localized error texts; the app installs the active language, tests keep the Chinese default. */
    @Volatile
    var texts: UpdateTexts = ZhStrings

    /** Dotted numeric comparison; non-numeric parts count as 0, a `-prerelease` suffix is ignored. */
    fun compareVersions(a: String, b: String): Int {
        val pa = versionParts(a)
        val pb = versionParts(b)
        for (i in 0 until maxOf(pa.size, pb.size)) {
            val c = (pa.getOrNull(i) ?: 0).compareTo(pb.getOrNull(i) ?: 0)
            if (c != 0) return c
        }
        return 0
    }

    fun normalizeVersion(tag: String): String = tag.trim().removePrefix("v").removePrefix("V")

    private fun versionParts(version: String): List<Int> =
        normalizeVersion(version)
            .substringBefore('-')
            .split('.')
            .map { it.toIntOrNull() ?: 0 }

    fun userAgent(currentVersion: String): String = "Fiche/$currentVersion (Android)"

    /** Ordered request URLs for [url]: the direct GitHub URL first, then every mirror. */
    fun candidateUrls(url: String, mirrorPrefixes: List<String> = Mirrors.PREFIXES): List<String> =
        listOf(url) + mirrorPrefixes.map { Mirrors.proxied(it, url) }

    fun parseLatestRelease(json: String): ReleaseInfo {
        val o = JSONObject(json)
        val tag = o.optString("tag_name").ifBlank { o.optString("name") }
        var apkName: String? = null
        var apkUrl: String? = null
        var apkSize = 0L
        val assets = o.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name")
                val url = asset.optString("browser_download_url")
                if (name.endsWith(".apk", ignoreCase = true) && url.isNotBlank()) {
                    apkName = name
                    apkUrl = url
                    apkSize = asset.optLong("size")
                    break
                }
            }
        }
        return ReleaseInfo(
            tag = tag,
            version = normalizeVersion(tag),
            title = o.optString("name").ifBlank { tag },
            notes = o.optString("body"),
            pageUrl = o.optString("html_url").ifBlank { Repo.RELEASES_URL },
            publishedAt = o.optString("published_at").take(10),
            apkName = apkName,
            apkUrl = apkUrl,
            apkSize = apkSize,
        )
    }

    /**
     * Fetches the latest release and compares it with [currentVersion]. Tries [primaryUrl]
     * (GitHub API by default) and falls back to [mirrorPrefixes] when it fails; a 404 is treated
     * as authoritative ("no release yet") and does not fall back. Blocking: call on IO.
     */
    fun checkLatest(
        currentVersion: String,
        primaryUrl: String = Repo.LATEST_API,
        mirrorPrefixes: List<String> = Mirrors.PREFIXES,
    ): UpdateCheck {
        var lastError = texts.unknownError
        for ((index, url) in candidateUrls(primaryUrl, mirrorPrefixes).withIndex()) {
            try {
                val body = httpGet(url, userAgent(currentVersion))
                val release = try {
                    parseLatestRelease(body)
                } catch (t: Throwable) {
                    throw SourceException(texts.parseResponseFailed)
                }
                return UpdateCheck(
                    release = release,
                    hasUpdate = compareVersions(release.version, currentVersion) > 0,
                    viaMirror = index > 0,
                )
            } catch (e: NoReleaseException) {
                throw IllegalStateException(texts.repoNoRelease)
            } catch (e: SourceException) {
                lastError = e.message ?: texts.unknownError
            } catch (e: IOException) {
                lastError = networkMessage(e)
            } catch (e: Exception) {
                lastError = e.message?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
            }
        }
        throw IllegalStateException(texts.checkFailedAllSources(lastError))
    }

    private fun httpGet(url: String, userAgent: String): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 6_000
            readTimeout = 12_000
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", userAgent)
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                val err = runCatching { conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty() }.getOrDefault("")
                val message = runCatching { JSONObject(err).optString("message") }.getOrNull().orEmpty()
                if (code == 404) throw NoReleaseException()
                val detail = if (code == 403 && message.contains("rate limit", ignoreCase = true)) {
                    texts.githubRateLimited
                } else {
                    "HTTP $code" + if (message.isNotBlank()) " · $message" else ""
                }
                throw SourceException(detail)
            }
            return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    /**
     * Downloads the update APK to [target], reporting progress in 0..1. Tries [url] directly first
     * and retries through [mirrorPrefixes] in order after a failure; progress resets to 0 before
     * each retry. Each attempt writes to a `.part` file so a failed download never leaves a
     * broken APK behind. Blocking: call on IO.
     */
    suspend fun downloadApk(
        url: String,
        target: File,
        userAgent: String,
        onProgress: suspend (Float) -> Unit,
        mirrorPrefixes: List<String> = Mirrors.PREFIXES,
    ): DownloadResult {
        var lastError = texts.unknownError
        for ((index, candidate) in candidateUrls(url, mirrorPrefixes).withIndex()) {
            if (index > 0) onProgress(0f)
            try {
                val size = downloadOnce(candidate, target, userAgent, onProgress)
                return DownloadResult(size = size, viaMirror = index > 0)
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                lastError = networkMessage(e)
            } catch (e: Exception) {
                lastError = e.message?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
            }
        }
        throw IllegalStateException(texts.downloadFailedAllSources(lastError))
    }

    private suspend fun downloadOnce(
        url: String,
        target: File,
        userAgent: String,
        onProgress: suspend (Float) -> Unit,
    ): Long {
        target.parentFile?.mkdirs()
        val part = File(target.parentFile, "${target.name}.part")
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", userAgent)
            setRequestProperty("Accept", "application/octet-stream")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw IllegalStateException(texts.downloadHttpFailed(code))
            val total = conn.contentLengthLong
            var read = 0L
            var lastReport = 0L
            conn.inputStream.use { input ->
                part.outputStream().use { out ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                        read += n
                        if (total > 0 && read - lastReport >= 256 * 1024) {
                            lastReport = read
                            onProgress((read.toFloat() / total).coerceIn(0f, 1f))
                        }
                    }
                }
            }
            if (total > 0 && read != total) {
                part.delete()
                throw IllegalStateException(texts.downloadIncomplete(read, total))
            }
            onProgress(1f)
            target.delete()
            if (!part.renameTo(target)) {
                part.copyTo(target, overwrite = true)
                part.delete()
            }
            return read
        } catch (e: Throwable) {
            runCatching { part.delete() }
            throw e
        } finally {
            conn.disconnect()
        }
    }

    private fun networkMessage(e: Throwable): String = when (e) {
        is SocketTimeoutException -> texts.networkTimeout
        is UnknownHostException -> texts.networkUnknownHost
        is ConnectException -> texts.networkRefused
        else -> e.message?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
    }
}
