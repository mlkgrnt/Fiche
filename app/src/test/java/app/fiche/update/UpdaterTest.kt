package app.fiche.update

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import java.io.InputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger

class UpdaterTest {

    private val releaseJson = """
        {
          "tag_name": "v0.7.0",
          "name": "Fiche v0.7.0",
          "body": "release notes",
          "html_url": "https://github.com/mlkgrnt/Fiche/releases/tag/v0.7.0",
          "published_at": "2026-12-21T12:00:00Z",
          "assets": [
            {"name": "fiche-0.7.0.apk", "size": 1234,
             "browser_download_url": "https://github.com/mlkgrnt/Fiche/releases/download/v0.7.0/fiche-0.7.0.apk"}
          ]
        }
    """.trimIndent()

    @Test
    fun compareVersionsHandlesDottedNumbers() {
        assertTrue(Updater.compareVersions("0.7.0", "0.6.0") > 0)
        assertTrue(Updater.compareVersions("0.6.0", "0.7.0") < 0)
        assertEquals(0, Updater.compareVersions("0.7.0", "0.7.0"))
        assertEquals(0, Updater.compareVersions("0.7", "0.7.0"))
        assertTrue(Updater.compareVersions("0.10.0", "0.9.9") > 0)
        assertTrue(Updater.compareVersions("1.0.0", "0.99.99") > 0)
    }

    @Test
    fun compareVersionsIgnoresPrefixAndPrereleaseSuffix() {
        assertEquals(0, Updater.compareVersions("v0.7.0", "0.7.0"))
        assertEquals(0, Updater.compareVersions("0.7.0-rc.2", "0.7.0"))
        assertTrue(Updater.compareVersions("0.8.0-beta.1", "0.7.0") > 0)
        assertTrue(Updater.compareVersions("0.7.1-rc.1", "0.7.0") > 0)
    }

    @Test
    fun normalizeVersionStripsLeadingV() {
        assertEquals("0.7.0", Updater.normalizeVersion("v0.7.0"))
        assertEquals("0.7.0", Updater.normalizeVersion("V0.7.0"))
        assertEquals("0.7.0", Updater.normalizeVersion(" 0.7.0 "))
        assertEquals("0.7.0", Updater.normalizeVersion("0.7.0"))
    }

    @Test
    fun userAgentFollowsGitHubRequirement() {
        assertEquals("Fiche/0.7.0 (Android)", Updater.userAgent("0.7.0"))
    }

    @Test
    fun repoPointsAtFiche() {
        assertEquals("mlkgrnt", Repo.OWNER)
        assertEquals("Fiche", Repo.NAME)
        assertEquals("https://github.com/mlkgrnt/Fiche", Repo.URL)
        assertEquals("https://api.github.com/repos/mlkgrnt/Fiche/releases/latest", Repo.LATEST_API)
    }

    @Test
    fun candidateUrlsPutsDirectGitHubFirstThenMirrors() {
        val urls = Updater.candidateUrls(
            "https://api.github.com/repos/mlkgrnt/Fiche/releases/latest",
            listOf("https://a.example/", "https://b.example"),
        )
        assertEquals(
            listOf(
                "https://api.github.com/repos/mlkgrnt/Fiche/releases/latest",
                "https://a.example/https://api.github.com/repos/mlkgrnt/Fiche/releases/latest",
                "https://b.example/https://api.github.com/repos/mlkgrnt/Fiche/releases/latest",
            ),
            urls,
        )
    }

    @Test
    fun mirrorPrefixesAreHttpsAndNonEmpty() {
        assertTrue(Mirrors.PREFIXES.isNotEmpty())
        assertTrue(Mirrors.PREFIXES.all { it.startsWith("https://") && it.endsWith("/") })
    }

    @Test
    fun checkLatestFallsBackToMirrorWhenPrimaryFails() {
        val mirrorHits = AtomicInteger()
        TinyHttpServer { path ->
            when {
                path == "/latest" -> TinyHttpServer.Response(503, """{"message":"Service Unavailable"}""".toByteArray())
                path.startsWith("/mirror/") -> {
                    mirrorHits.incrementAndGet()
                    TinyHttpServer.Response(200, releaseJson.toByteArray(), "application/json")
                }
                else -> TinyHttpServer.Response(404)
            }
        }.use { server ->
            val check = Updater.checkLatest(
                currentVersion = "0.6.0",
                primaryUrl = "http://127.0.0.1:${server.port}/latest",
                mirrorPrefixes = listOf("http://127.0.0.1:${server.port}/mirror/"),
            )
            assertTrue(check.hasUpdate)
            assertTrue(check.viaMirror)
            assertEquals("0.7.0", check.release.version)
            assertEquals("fiche-0.7.0.apk", check.release.apkName)
            assertEquals(1234L, check.release.apkSize)
            assertEquals(1, mirrorHits.get())
        }
    }

    @Test
    fun checkLatestUsesDirectSourceWithoutTouchingMirrors() {
        val mirrorHits = AtomicInteger()
        TinyHttpServer { path ->
            when {
                path == "/latest" -> TinyHttpServer.Response(200, releaseJson.toByteArray(), "application/json")
                path.startsWith("/mirror/") -> {
                    mirrorHits.incrementAndGet()
                    TinyHttpServer.Response(500)
                }
                else -> TinyHttpServer.Response(404)
            }
        }.use { server ->
            val check = Updater.checkLatest(
                currentVersion = "0.6.0",
                primaryUrl = "http://127.0.0.1:${server.port}/latest",
                mirrorPrefixes = listOf("http://127.0.0.1:${server.port}/mirror/"),
            )
            assertTrue(check.hasUpdate)
            assertFalse(check.viaMirror)
            assertEquals(0, mirrorHits.get())
        }
    }

    @Test
    fun checkLatestTreatsNotFoundAsDefinitive() {
        val mirrorHits = AtomicInteger()
        TinyHttpServer { path ->
            when {
                path == "/latest" -> TinyHttpServer.Response(404, """{"message":"Not Found"}""".toByteArray())
                path.startsWith("/mirror/") -> {
                    mirrorHits.incrementAndGet()
                    TinyHttpServer.Response(200, releaseJson.toByteArray(), "application/json")
                }
                else -> TinyHttpServer.Response(404)
            }
        }.use { server ->
            try {
                Updater.checkLatest(
                    currentVersion = "0.6.0",
                    primaryUrl = "http://127.0.0.1:${server.port}/latest",
                    mirrorPrefixes = listOf("http://127.0.0.1:${server.port}/mirror/"),
                )
                fail("expected no-release error")
            } catch (e: IllegalStateException) {
                assertTrue(e.message.orEmpty().contains("还没有发布 Release"))
            }
            assertEquals(0, mirrorHits.get())
        }
    }

    @Test
    fun downloadFallsBackToMirrorWhenPrimaryFails() {
        val payload = "APK-DATA-0123456789".toByteArray()
        TinyHttpServer { path ->
            when {
                path == "/asset" -> TinyHttpServer.Response(502, "nope".toByteArray())
                path.startsWith("/mirror/") -> TinyHttpServer.Response(200, payload)
                else -> TinyHttpServer.Response(404)
            }
        }.use { server ->
            val dir = Files.createTempDirectory("fiche-download-test").toFile()
            try {
                val target = File(dir, "fiche-0.7.0.apk")
                val progress = ArrayList<Float>()
                val result = runBlocking {
                    Updater.downloadApk(
                        url = "http://127.0.0.1:${server.port}/asset",
                        target = target,
                        userAgent = "Fiche/0.6.0 (Android)",
                        onProgress = { progress.add(it) },
                        mirrorPrefixes = listOf("http://127.0.0.1:${server.port}/mirror/"),
                    )
                }
                assertTrue(result.viaMirror)
                assertEquals(payload.size.toLong(), result.size)
                assertArrayEquals(payload, target.readBytes())
                assertFalse(File(dir, "fiche-0.7.0.apk.part").exists())
                assertTrue(progress.contains(1f))
            } finally {
                dir.deleteRecursively()
            }
        }
    }

    @Test
    fun downloadFailsCleanlyWhenEverySourceFails() {
        TinyHttpServer { path ->
            when {
                path == "/asset" -> TinyHttpServer.Response(500)
                path.startsWith("/mirror/") -> TinyHttpServer.Response(503)
                else -> TinyHttpServer.Response(404)
            }
        }.use { server ->
            val dir = Files.createTempDirectory("fiche-download-fail").toFile()
            try {
                val target = File(dir, "fiche-0.7.0.apk")
                try {
                    runBlocking {
                        Updater.downloadApk(
                            url = "http://127.0.0.1:${server.port}/asset",
                            target = target,
                            userAgent = "Fiche/0.6.0 (Android)",
                            onProgress = {},
                            mirrorPrefixes = listOf("http://127.0.0.1:${server.port}/mirror/"),
                        )
                    }
                    fail("expected download failure")
                } catch (e: IllegalStateException) {
                    assertTrue(e.message.orEmpty().contains("GitHub 与备用镜像均不可用"))
                }
                assertFalse(target.exists())
                assertFalse(File(dir, "fiche-0.7.0.apk.part").exists())
            } finally {
                dir.deleteRecursively()
            }
        }
    }

    /** Minimal loopback HTTP server built on [ServerSocket] (jdk.httpserver is not on the test classpath). */
    private class TinyHttpServer(private val handler: (String) -> Response) : AutoCloseable {
        data class Response(val code: Int, val body: ByteArray = ByteArray(0), val contentType: String? = null)

        private val socket = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
        val port: Int get() = socket.localPort
        private val thread = Thread {
            while (!socket.isClosed) {
                val client = try {
                    socket.accept()
                } catch (_: Exception) {
                    break
                }
                client.use { s ->
                    try {
                        val input = s.getInputStream()
                        val requestLine = readLine(input) ?: return@use
                        val path = requestLine.split(" ").getOrNull(1).orEmpty()
                        while (true) {
                            val line = readLine(input) ?: break
                            if (line.isEmpty()) break
                        }
                        val response = handler(path)
                        val out = s.getOutputStream()
                        val head = buildString {
                            append("HTTP/1.1 ${response.code} ${reason(response.code)}\r\n")
                            append("Content-Length: ${response.body.size}\r\n")
                            response.contentType?.let { append("Content-Type: $it\r\n") }
                            append("Connection: close\r\n\r\n")
                        }
                        out.write(head.toByteArray(Charsets.US_ASCII))
                        out.write(response.body)
                        out.flush()
                    } catch (_: Exception) {
                        // Client went away or request was malformed; nothing useful to do in a test server.
                    }
                }
            }
        }.apply {
            isDaemon = true
            start()
        }

        private fun readLine(input: InputStream): String? {
            val sb = StringBuilder()
            while (true) {
                val b = input.read()
                if (b < 0) return if (sb.isEmpty()) null else sb.toString()
                if (b == '\n'.code) return sb.toString().trimEnd('\r')
                sb.append(b.toChar())
            }
        }

        private fun reason(code: Int): String = when (code) {
            200 -> "OK"
            404 -> "Not Found"
            500 -> "Internal Server Error"
            502 -> "Bad Gateway"
            503 -> "Service Unavailable"
            else -> "Status"
        }

        override fun close() {
            runCatching { socket.close() }
            thread.join(500)
        }
    }
}
