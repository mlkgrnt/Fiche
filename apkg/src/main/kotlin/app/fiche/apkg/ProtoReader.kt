package app.fiche.apkg

/**
 * Tiny protobuf wire-format reader. Only the handful of fields this app needs are decoded,
 * and unknown fields are skipped, so no generated code or `.proto` files are required.
 */
internal class ProtoReader(private val buf: ByteArray, private var pos: Int = 0, private val end: Int = buf.size) {

    fun hasMore(): Boolean = pos < end

    data class Tag(val field: Int, val wire: Int)

    fun readTag(): Tag {
        val key = readVarint()
        return Tag((key ushr 3).toInt(), (key and 7L).toInt())
    }

    fun readVarint(): Long {
        var result = 0L
        var shift = 0
        while (true) {
            if (pos >= end) throw IllegalStateException("truncated varint")
            val b = buf[pos].toInt() and 0xFF
            pos++
            result = result or ((b and 0x7F).toLong() shl shift)
            if ((b and 0x80) == 0) return result
            shift += 7
            if (shift > 63) throw IllegalStateException("varint too long")
        }
    }

    fun readBytes(): ByteArray {
        val len = readVarint().toInt()
        if (len < 0 || pos + len > end) throw IllegalStateException("length-delimited field out of bounds")
        val out = buf.copyOfRange(pos, pos + len)
        pos += len
        return out
    }

    fun readSubMessage(): ProtoReader {
        val bytes = readBytes()
        return ProtoReader(bytes)
    }

    fun skip(wire: Int) {
        when (wire) {
            0 -> readVarint()
            1 -> pos += 8
            2 -> {
                val len = readVarint().toInt()
                if (len < 0) throw IllegalStateException("negative length")
                pos += len
            }
            5 -> pos += 4
            else -> throw IllegalStateException("unsupported wire type $wire at $pos/$end")
        }
        if (pos > end) throw IllegalStateException("skip out of bounds")
    }

    fun readString(): String = readBytes().toString(Charsets.UTF_8)

    companion object {
        fun of(bytes: ByteArray): ProtoReader = ProtoReader(bytes)

        fun stringField(bytes: ByteArray, field: Int): String? {
            val r = of(bytes)
            while (r.hasMore()) {
                val tag = r.readTag()
                if (tag.field == field && tag.wire == 2) return r.readString()
                r.skip(tag.wire)
            }
            return null
        }

        fun varintField(bytes: ByteArray, field: Int, default: Int = 0): Int {
            val r = of(bytes)
            while (r.hasMore()) {
                val tag = r.readTag()
                if (tag.field == field && tag.wire == 0) return r.readVarint().toInt()
                r.skip(tag.wire)
            }
            return default
        }
    }
}
