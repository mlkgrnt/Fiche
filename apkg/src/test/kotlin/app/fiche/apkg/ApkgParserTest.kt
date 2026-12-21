package app.fiche.apkg

import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipFile
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.Test

class ApkgParserTest {

    private fun withPackage(name: String, block: (ApkgPackage, File) -> Unit) {
        val url = javaClass.classLoader.getResource("samples/$name") ?: error("missing sample $name")
        val tmp = createTempDir("fiche-apkg-$name")
        try {
            val apkg = File(tmp, name)
            url.openStream().use { input -> apkg.outputStream().use { input.copyTo(it) } }
            val work = File(tmp, "work")
            ApkgParser(JdbcSqlDriver()).parse(apkg, work).use { pkg -> block(pkg, tmp) }
        } finally {
            tmp.deleteRecursively()
        }
    }

    @Test
    fun modernPackageFromOfficialExporter() = withPackage("fiche_modern.apkg") { pkg, tmp ->
        assertEquals(3, pkg.metaVersion)
        assertEquals(18, pkg.schemaVersion)

        val byName = pkg.noteTypes.associateBy { it.name }
        assertEquals(setOf("Basic", "Cloze", "Rich Note", "Code"), byName.keys)

        val rich = byName.getValue("Rich Note")
        assertEquals(NoteTypeKind.STANDARD, rich.kind)
        assertEquals(listOf("Expression", "Reading", "Meaning", "Example", "Notes"), rich.fields)
        assertEquals(1, rich.templates.size)
        val t = rich.templates.single()
        assertEquals("Card 1", t.name)
        assertEquals("<div class=expr>{{Expression}}</div><div class=reading>{{Reading}}</div>", t.qfmt)
        assertTrue(t.afmt.startsWith("{{FrontSide}}<hr id=answer><div class=meaning>{{Meaning}}</div>"))
        assertTrue(rich.css.contains("font-size: 20px"))
        assertTrue(rich.css.contains("text-align: center"))

        val cloze = byName.getValue("Cloze")
        assertEquals(NoteTypeKind.CLOZE, cloze.kind)
        assertEquals(listOf("Text", "Back Extra"), cloze.fields)
        assertEquals("{{cloze:Text}}", cloze.templates.single().qfmt)

        assertEquals(listOf("Front", "Back"), byName.getValue("Basic").fields)
        assertEquals(listOf("Front", "Back"), byName.getValue("Code").fields)

        val deckNames = pkg.decks.map { it.name }
        assertEquals(
            listOf("Default", "Fiche", "Fiche::Cloze", "Fiche::Code", "Fiche::Rich", "Fiche::Vocab EN"),
            deckNames,
        )
        assertTrue(deckNames.none { it.contains('\u001f') })
        assertEquals("Fiche", pkg.decks.first { it.name == "Fiche::Rich" }.parentName)

        assertEquals(10, pkg.notes.size)
        assertEquals(13, pkg.cards.size)

        val vocabDeckId = pkg.decks.first { it.name == "Fiche::Vocab EN" }.id
        val vocabNoteIds = pkg.notes.filter { it.noteTypeId == byName.getValue("Basic").id }.map { it.id }
        assertEquals(3, vocabNoteIds.size)
        val vocabCards = pkg.cards.filter { it.deckId == vocabDeckId }
        assertEquals(3, vocabCards.size)

        val first = vocabCards.minBy { it.id }
        assertEquals(2, first.type)
        assertEquals(2, first.queue)
        assertEquals(7, first.interval)
        assertEquals(2500, first.easeFactor)
        assertEquals(3, first.reps)
        assertEquals(0, first.lapses)
        assertEquals(20000, first.due)

        val second = vocabCards.sortedBy { it.id }[1]
        assertEquals(21, second.interval)
        assertEquals(2300, second.easeFactor)
        assertEquals(1, second.lapses)

        val photo = pkg.notes.first { it.fields.first() == "photosynthesis" }
        assertEquals(listOf("vocab"), photo.tags)
        assertEquals(2, photo.fields.size)
        assertTrue(photo.fields[1].contains("<i>Chlorophyll</i>"))

        val clozeNote = pkg.notes.first { it.fields.first().contains("chloroplast") }
        assertTrue(clozeNote.fields.first().contains("{{c1::chloroplast}}"))
        assertEquals(2, pkg.cards.count { it.noteId == clozeNote.id })

        // media: zstd payloads matched to the protobuf manifest by SHA-1
        assertEquals(6, pkg.media.size)
        val names = pkg.media.map { it.name }.toSet()
        assertTrue(names.containsAll(setOf("cell.png", "slide1.png", "slide2.png", "中文 图.png", "hello.wav", "diagram.svg")))
        assertTrue(pkg.media.all { it.entryName != null && it.entryName!!.all { c -> c.isDigit() } })
        val wav = pkg.media.first { it.name == "hello.wav" }
        assertEquals(4044, wav.size)
        assertNotNull(wav.sha1)

        val out = File(tmp, "media_out")
        assertEquals(6, pkg.extractMedia(out))
        val wavOut = File(out, "hello.wav")
        assertTrue(wavOut.isFile)
        val bytes = wavOut.readBytes()
        assertEquals(4044, bytes.size)
        assertEquals("RIFF", bytes.copyOfRange(0, 4).toString(Charsets.US_ASCII))
        assertEquals(wav.sha1, MessageDigest.getInstance("SHA-1").digest(bytes).joinToString("") { "%02x".format(it) })

        val cjk = File(out, "中文 图.png")
        assertTrue(cjk.isFile)
        assertEquals(listOf<Byte>(0x89.toByte(), 0x50, 0x4E, 0x47), cjk.readBytes().take(4))
        assertTrue(pkg.media.first { it.name == "中文 图.png" }.sha1 == MessageDigest.getInstance("SHA-1").digest(cjk.readBytes()).joinToString("") { "%02x".format(it) })
    }

    @Test
    fun legacyOfficialExport() = withPackage("fiche_legacy_official.apkg") { pkg, tmp ->
        assertEquals(2, pkg.metaVersion)
        assertEquals(11, pkg.schemaVersion)

        assertEquals(setOf("Basic", "Cloze", "Rich Note", "Code"), pkg.noteTypes.map { it.name }.toSet())
        assertEquals(NoteTypeKind.CLOZE, pkg.noteTypes.first { it.name == "Cloze" }.kind)
        val rich = pkg.noteTypes.first { it.name == "Rich Note" }
        assertEquals(listOf("Expression", "Reading", "Meaning", "Example", "Notes"), rich.fields)
        assertTrue(rich.templates.single().qfmt.startsWith("<div class=expr>"))
        assertTrue(rich.templates.single().afmt.startsWith("{{FrontSide}}<hr id=answer>"))

        assertEquals(6, pkg.decks.size)
        assertTrue(pkg.decks.any { it.name == "Fiche::Vocab EN" })
        assertEquals(10, pkg.notes.size)
        assertEquals(13, pkg.cards.size)

        // legacy packages keep the JSON media manifest
        assertEquals(6, pkg.media.size)
        val svg = pkg.media.first { it.name == "diagram.svg" }
        assertNull(svg.sha1)
        assertEquals(126, svg.size)
        assertTrue(svg.entryName != null && svg.entryName!!.all { it.isDigit() })

        val out = File(tmp, "media_out")
        assertEquals(6, pkg.extractMedia(out))
        val svgText = File(out, "diagram.svg").readText()
        assertTrue(svgText.startsWith("<svg"))
        assertTrue(File(out, "中文 图.png").isFile)
    }

    @Test
    fun genankiThirdPartyLegacyPackage() = withPackage("fiche_genanki_legacy.apkg") { pkg, tmp ->
        assertEquals(1, pkg.metaVersion)
        assertEquals(11, pkg.schemaVersion)
        assertEquals(1, pkg.noteTypes.size)
        val nt = pkg.noteTypes.single()
        assertEquals("Fiche Genanki Basic", nt.name)
        assertEquals(listOf("Question", "Answer"), nt.fields)
        assertEquals(listOf("{{Question}}"), nt.templates.map { it.qfmt })
        assertEquals(listOf("Default", "Fiche Genanki Legacy"), pkg.decks.map { it.name })
        assertEquals(2, pkg.notes.size)
        assertEquals(2, pkg.cards.size)
        assertEquals(listOf("geo", "vocab"), pkg.notes.flatMap { it.tags }.distinct())

        assertEquals(setOf("slide1.png", "hello.wav"), pkg.media.map { it.name }.toSet())
        val out = File(tmp, "media_out")
        assertEquals(2, pkg.extractMedia(out))
        assertEquals(163, File(out, "slide1.png").length())
        assertEquals(4044, File(out, "hello.wav").length())

        // reading through the zip at hand yields the same numbers as the raw archive
        ZipFile(File(tmp, "fiche_genanki_legacy.apkg")).use { zip ->
            assertEquals("collection.anki2", zip.entries().toList().first { it.name.startsWith("collection.") }.name)
        }
    }

    @Test
    fun communityFixturesFromAnkiAndAnkiDroid() {
        withPackage("anki_upstream_media.apkg") { pkg, tmp ->
            assertEquals(1, pkg.metaVersion)
            assertEquals(11, pkg.schemaVersion)
            assertEquals(1, pkg.notes.size)
            assertEquals(1, pkg.cards.size)
            assertEquals(listOf("foo.wav"), pkg.media.map { it.name })
            val out = File(tmp, "m")
            pkg.extractMedia(out)
            assertEquals(4, File(out, "foo.wav").length())
        }
        withPackage("ankidroid_templates.apkg") { pkg, _ ->
            assertEquals(11, pkg.schemaVersion)
            assertEquals(48, pkg.notes.size)
            assertEquals(146, pkg.cards.size)
            assertTrue(pkg.noteTypes.size >= 2)
        }
        withPackage("ankidroid_update3.apkg") { pkg, _ ->
            assertEquals(11, pkg.schemaVersion)
            assertEquals(1, pkg.notes.size)
            assertEquals(1, pkg.cards.size)
        }
    }
}

private fun createTempDir(prefix: String): File =
    kotlin.io.path.createTempDirectory(prefix).toFile()
