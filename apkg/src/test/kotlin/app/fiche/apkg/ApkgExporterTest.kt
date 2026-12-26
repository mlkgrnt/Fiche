package app.fiche.apkg

import java.io.File
import java.io.FileOutputStream
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.junit.Test

class ApkgExporterTest {

    @Test
    fun exportedPackageRoundTripsThroughParserWithSchedulingAndMedia() {
        val root = kotlin.io.path.createTempDirectory("fiche-export-test").toFile()
        try {
            val media = File(root, "hello.txt").apply { writeText("hello media") }
            val now = 1_800_000_000_000L
            val crt = 1_799_990_400L
            val data = ExportPackage(
                crtSec = crt,
                nowMs = now,
                noteTypes = listOf(
                    ExportNoteType(
                        id = 1_700_000_000_001L,
                        name = "Basic (card)",
                        isCloze = false,
                        fields = listOf("Front", "Back"),
                        templates = emptyList(),
                    ),
                ),
                decks = listOf(
                    ExportDeck(1_700_000_000_101L, "Pkg"),
                    ExportDeck(1_700_000_000_102L, "Pkg::Sub"),
                ),
                notes = listOf(
                    ExportNote(10L, "guid-1", 1_700_000_000_001L, listOf("Question <b>1</b>", "Answer 1"), listOf("tag")),
                    ExportNote(11L, "guid-2", 1_700_000_000_001L, listOf("Question 2", "Answer 2")),
                ),
                cards = listOf(
                    ExportCard(
                        id = 20L, noteId = 10L, deckId = 1_700_000_000_102L, ord = 0,
                        type = 2, queue = 2, due = 10L, interval = 7, easeFactor = 2500,
                        reps = 3, lapses = 1, dataJson = "{\"s\":7.5,\"d\":4.2}",
                    ),
                    ExportCard(
                        id = 21L, noteId = 11L, deckId = 1_700_000_000_101L, ord = 0,
                        type = 0, queue = 0, due = 0L,
                    ),
                ),
                revlogs = listOf(
                    ExportRevlog(id = 1_800_000_000_010L, cardId = 20L, ease = 3, interval = 7, lastInterval = 3, factor = 2500, timeMs = 1500, type = 1),
                ),
                ficheExtensionJson = "{\"format\":\"fiche-export\",\"version\":1}",
            )
            val outFile = File(root, "out.apkg")
            val stats = ApkgExporter(JdbcSqlDriver(), File(root, "work")).export(
                data = data,
                mediaFiles = listOf(ExportMediaFile("hello.txt", media), ExportMediaFile("../bad.txt", media)),
                output = FileOutputStream(outFile),
            )
            assertEquals(2, stats.notes)
            assertEquals(2, stats.cards)
            assertEquals(1, stats.revlogs)
            assertEquals(1, stats.media)

            ApkgParser(JdbcSqlDriver()).parse(outFile, File(root, "parse")).use { pkg ->
                assertEquals(2, pkg.metaVersion)
                assertEquals(11, pkg.schemaVersion)
                assertEquals(crt, pkg.crt)
                assertEquals(listOf("Basic (card)"), pkg.noteTypes.map { it.name })
                assertEquals(listOf("Front", "Back"), pkg.noteTypes.single().fields)
                assertTrue(pkg.noteTypes.single().templates.single().qfmt.contains("Front"))
                assertEquals(setOf("Default", "Pkg", "Pkg::Sub"), pkg.decks.map { it.name }.toSet())
                assertEquals(2, pkg.notes.size)
                assertEquals(listOf("Question <b>1</b>", "Answer 1"), pkg.notes.first { it.guid == "guid-1" }.fields)
                assertEquals(listOf("tag"), pkg.notes.first { it.guid == "guid-1" }.tags)

                val review = pkg.cards.first { it.id == 20L }
                assertEquals(2, review.type)
                assertEquals(2, review.queue)
                assertEquals(10L, review.due)
                assertEquals(7, review.interval)
                assertEquals(2500, review.easeFactor)
                assertEquals(3, review.reps)
                assertEquals(1, review.lapses)
                assertTrue(review.data.contains("\"s\":7.5"))

                val fresh = pkg.cards.first { it.id == 21L }
                assertEquals(0, fresh.type)
                assertEquals(0, fresh.queue)
                assertEquals(1L, fresh.due)

                val log = pkg.revlogs.single()
                assertEquals(20L, log.cardId)
                assertEquals(3, log.ease)
                assertEquals(7, log.interval)
                assertEquals(1500, log.timeMs)

                val mediaOut = File(root, "media-out")
                assertEquals(1, pkg.extractMedia(mediaOut))
                assertEquals("hello media", File(mediaOut, "hello.txt").readText())
            }
            val entries = java.util.zip.ZipFile(outFile).use { zip -> zip.entries().toList().map { it.name } }
            assertTrue("fiche_progress.json" in entries)
            assertTrue("collection.anki21" in entries && "collection.anki2" in entries)
            assertNotNull(java.util.zip.ZipFile(outFile).use { zip -> zip.getEntry("meta") })
        } finally {
            root.deleteRecursively()
        }
    }
}
