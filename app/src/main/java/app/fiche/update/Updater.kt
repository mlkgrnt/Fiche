package app.fiche.update

import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** GitHub repository the app checks for updates; shown on the in-app download & update page. */
object Repo {
    const val OWNER = "mlkgrnt"
    const val NAME = "Fiche"
    const val URL = "https://github.com/$OWNER/$NAME"
    const val RELEASES_URL = "$URL/releases"
    const val LATEST_API = "https://api.github.com/repos/$OWNER/$NAME/releases/latest"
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

data class UpdateCheck(val release: ReleaseInfo, val hasUpdate: Boolean)

/**
 * Minimal GitHub Releases client for the in-app update check and APK download. Uses plain
 * [HttpURLConnection] (no third-party HTTP stack) and only talks to github.com /
 * api.github.com / objects.githubusercontent.com.
 */
object Updater {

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

    /** Fetches the latest release and compares it with [currentVersion]. Blocking: call on IO. */
    fun checkLatest(currentVersion: String): UpdateCheck {
        val body = httpGet(Repo.LATEST_API, userAgent(currentVersion))
        val release = parseLatestRelease(body)
        return UpdateCheck(release, compareVersions(release.version, currentVersion) > 0)
    }

    private fun httpGet(url: String, userAgent: String): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", userAgent)
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                val err = runCatching { conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty() }.getOrDefault("")
                val message = runCatching { JSONObject(err).optString("message") }.getOrNull().orEmpty()
                throw IllegalStateException(
                    when {
                        code == 404 -> "仓库还没有发布 Release"
                        code == 403 && message.contains("rate limit", ignoreCase = true) ->
                            "GitHub API 请求过于频繁，请稍后再试"
                        else -> "检查更新失败（HTTP $code${if (message.isNotBlank()) " · $message" else ""}）"
                    }
                )
            }
            return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    /**
     * Downloads [url] to [target], reporting progress in 0..1. Writes to a `.part` file first so
     * a cancelled/failed download never leaves a broken APK. Blocking: call on IO.
     */
    suspend fun downloadApk(
        url: String,
        target: File,
        userAgent: String,
        onProgress: suspend (Float) -> Unit,
    ): Long {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("User-Agent", userAgent)
            setRequestProperty("Accept", "application/octet-stream")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw IllegalStateException("下载失败（HTTP $code）")
            val total = conn.contentLengthLong
            target.parentFile?.mkdirs()
            val part = File(target.parentFile, "${target.name}.part")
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
                throw IllegalStateException("下载不完整（$read / $total 字节）")
            }
            onProgress(1f)
            target.delete()
            if (!part.renameTo(target)) {
                part.copyTo(target, overwrite = true)
                part.delete()
            }
            return read
        } finally {
            conn.disconnect()
        }
    }
}
