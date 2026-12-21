package app.fiche.apkg

import java.io.ByteArrayOutputStream
import kotlin.test.assertEquals
import org.junit.Test

class ProtoReaderTest {

    private fun tag(field: Int, wire: Int): ByteArray = varint(((field shl 3) or wire).toLong())
    private fun varint(value: Long): ByteArray {
        val out = ByteArrayOutputStream()
        var v = value
        while (true) {
            if (v and 0x7FL.inv() == 0L) {
                out.write(v.toInt())
                return out.toByteArray()
            }
            out.write(((v and 0x7F) or 0x80).toInt())
            v = v ushr 7
        }
    }

    @Test
    fun readsMultiByteVarintsAndSkipsUnknownFields() {
        val buf = ByteArrayOutputStream()
        // field 1 (varint) = 300 -> AC 02
        buf.write(tag(1, 0)); buf.write(varint(300))
        // field 3 (string) = "hello"
        buf.write(tag(3, 2)); buf.write(varint(5)); buf.write("hello".toByteArray())
        // field 5 (string) = 200 bytes, length needs a two-byte varint
        buf.write(tag(5, 2)); buf.write(varint(200)); buf.write(ByteArray(200) { 'x'.code.toByte() })
        // field 9 (varint) = 1, then an unreadable field skipped after the ones we want
        buf.write(tag(9, 0)); buf.write(varint(1))
        val bytes = buf.toByteArray()

        assertEquals(300, ProtoReader.varintField(bytes, 1))
        assertEquals("hello", ProtoReader.stringField(bytes, 3))
        assertEquals("x".repeat(200), ProtoReader.stringField(bytes, 5))
        assertEquals(-1, ProtoReader.varintField(bytes, 42, default = -1))
        assertEquals(null, ProtoReader.stringField(bytes, 4))
    }

    @Test
    fun readsNestedMessages() {
        val inner = ByteArrayOutputStream()
        inner.write(tag(1, 2)); inner.write(varint(3)); inner.write("q!!".toByteArray())
        val outer = ByteArrayOutputStream()
        outer.write(tag(2, 2)); outer.write(varint(inner.size().toLong())); outer.write(inner.toByteArray())

        val r = ProtoReader.of(outer.toByteArray())
        val t = r.readTag()
        assertEquals(2, t.field)
        assertEquals(2, t.wire)
        val sub = r.readSubMessage()
        val innerTag = sub.readTag()
        assertEquals(1, innerTag.field)
        assertEquals(2, innerTag.wire)
        assertEquals("q!!", sub.readString())
        assertEquals(false, sub.hasMore())
    }
}
