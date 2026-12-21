package app.fiche.apkg

import com.qyntrax.unzstd.ZstdInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/**
 * Reads the container layers of an `.apkg`: zip entries, optional zstd compression, the media manifest
 * and the collection SQLite file. Handles all three layouts Anki has shipped:
 *
 *  - meta 1: `collection.anki2` + JSON `media` manifest (very old / third-party exporters)
 *  - meta 2: `collection.anki21` + JSON `media` manifest (Anki "legacy" export)
 *  - meta 3: `collection.anki21b` (zstd) + zstd media files + protobuf `media` manifest (current Anki)
 */
internal class ApkgArchive(file: File) : AutoCloseable {

    private val zip = ZipFile(file)
    private val entries: Map<String, ZipEntry> = zip.entries().toList().associateBy { it.name }

    /** `meta` protobuf: field 1 = package layout version. Missing entry means version 1. */
    val metaVersion: Int = run {
        val entry = entries["meta"] ?: return@run 1
        val bytes = zip.getInputStream(entry).use { it.readBytes() }
        ProtoReader.varintField(bytes, 1, default = 1)
    }

    private val dbEntryName: String = when {
        "collection.anki21b" in entries -> "collection.anki21b"
        "collection.anki21" in entries -> "collection.anki21"
        "collection.anki2" in entries -> "collection.anki2"
        else -> throw ApkgFormatException("No collection database in package (missing collection.anki2/anki21/anki21b)")
    }

    fun extractCollection(target: File) {
        target.parentFile?.mkdirs()
        openEntry(dbEntryName).use { input ->
            target.outputStream().buffered().use { output -> input.copyTo(output) }
        }
    }

    /** Wraps a zip entry stream in zstd decompression when the payload actually starts with a zstd frame. */
    private fun openEntry(name: String): InputStream {
        val entry = entries[name] ?: throw ApkgFormatException("Missing zip entry: $name")
        val raw = BufferedInputStream(zip.getInputStream(entry), 64 * 1024)
        raw.mark(4)
        val head = ByteArray(4)
        val read = raw.read(head)
        raw.reset()
        return if (read == 4 && isZstdMagic(head)) ZstdInputStream(raw) else raw
    }

    fun listMedia(): List<MediaEntry> {
        val entry = entries["media"] ?: return emptyList()
        val raw = zip.getInputStream(entry).use { it.readBytes() }
        return if (raw.size >= 4 && isZstdMagic(raw)) {
            val manifestBytes = ZstdInputStream(raw.inputStream()).use { it.readBytes() }
            parseModernManifest(manifestBytes)
        } else {
            parseLegacyManifest(raw)
        }
    }

    /** Current Anki layout: protobuf manifest { name, size, sha1 }, payloads zstd compressed under numeric entries. */
    private fun parseModernManifest(bytes: ByteArray): List<MediaEntry> {
        val records = mutableListOf<Triple<String, Long, String?>>()
        val reader = ProtoReader.of(bytes)
        while (reader.hasMore()) {
            val tag = reader.readTag()
            if (tag.field == 1 && tag.wire == 2) {
                val sub = reader.readSubMessage()
                var name = ""
                var size = 0L
                var sha1: String? = null
                while (sub.hasMore()) {
                    val t = sub.readTag()
                    when {
                        t.field == 1 && t.wire == 2 -> name = sub.readString()
                        t.field == 2 && t.wire == 0 -> size = sub.readVarint()
                        t.field == 3 && t.wire == 2 -> sha1 = sub.readBytes().toHex()
                        else -> sub.skip(t.wire)
                    }
                }
                if (name.isNotEmpty()) records += Triple(name, size, sha1)
            } else {
                reader.skip(tag.wire)
            }
        }

        // The zip entry names carry no meaning (0, 1, 2, ...); match them to the manifest by SHA-1.
        val entryBySha1 = mutableMapOf<String, String>()
        for (entry in entries.values) {
            if (entry.isDirectory || !entry.name.all { it.isDigit() }) continue
            val digest = openEntry(entry.name).use { input ->
                val md = MessageDigest.getInstance("SHA-1")
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    md.update(buf, 0, n)
                }
                md.digest().toHex()
            }
            entryBySha1[digest] = entry.name
        }
        return records.map { (name, size, sha1) ->
            MediaEntry(name = name, entryName = sha1?.let { entryBySha1[it] }, size = size, sha1 = sha1)
        }
    }

    /** Legacy layouts: JSON object mapping numeric zip entries to file names. */
    private fun parseLegacyManifest(bytes: ByteArray): List<MediaEntry> {
        val obj = Json.parseToJsonElement(bytes.toString(Charsets.UTF_8)).jsonObject
        return obj.entries.mapNotNull { (key, value) ->
            val name = (value as? kotlinx.serialization.json.JsonPrimitive)?.content ?: return@mapNotNull null
            MediaEntry(name = name, entryName = key, size = entries[key]?.size ?: -1L, sha1 = null)
        }
    }

    fun openMedia(entryName: String): InputStream = openEntry(entryName)

    fun readMedia(entry: MediaEntry): ByteArray? {
        val entryName = entry.entryName ?: return null
        return openEntry(entryName).use { it.readBytes() }
    }

    override fun close() {
        zip.close()
    }

    private companion object {
        fun isZstdMagic(b: ByteArray): Boolean =
            b[0] == 0x28.toByte() && b[1] == 0xB5.toByte() && b[2] == 0x2F.toByte() && b[3] == 0xFD.toByte()
    }
}

class ApkgFormatException(message: String) : Exception(message)

internal fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
