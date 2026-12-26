package app.fiche.data

import app.fiche.apkg.Card
import app.fiche.apkg.Revlog
import app.fiche.render.CardLayout
import app.fiche.render.ChoiceContent
import app.fiche.render.ChoiceOption
import app.fiche.render.FieldMapping
import app.fiche.srs.CardState
import app.fiche.srs.Rating
import app.fiche.srs.ReviewLog
import app.fiche.srs.SrsCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AnkiTransferTest {

    private val day = AnkiScheduleMapper.DAY_MS
    private val crtSec = 1_800_000_000L
    private val now = crtSec * 1000L + 3 * day

    @Test
    fun ankiReviewCardKeepsDueDateAndUsesFsrsMemoryStateWhenPresent() {
        val card = Card(
            id = 10L, noteId = 1L, deckId = 2L, ord = 0,
            type = 2, queue = 2, due = 10L, interval = 7, easeFactor = 2500,
            reps = 4, lapses = 1, originalDue = 0L, originalDeckId = 0L, flags = 0,
            data = "{\"s\":9.5,\"d\":3.4}",
        )
        val srs = AnkiScheduleMapper.fromAnki(card, crtSec, now, latestReviewMs = now - day)
        assertEquals(CardState.REVIEW, srs.state)
        assertEquals(crtSec * 1000L + 10 * day, srs.dueMs)
        assertEquals(9.5, srs.stability)
        assertEquals(3.4, srs.difficulty)
        assertEquals(now - day, srs.lastReviewMs)
        assertEquals(4, srs.reps)
        assertEquals(1, srs.lapses)

        val noData = card.copy(data = "")
        val estimated = AnkiScheduleMapper.fromAnki(noData, crtSec, now)
        assertEquals(7.0, estimated.stability)
        assertEquals(AnkiScheduleMapper.difficultyFromEase(2500), estimated.difficulty)
        assertTrue(estimated.lastReviewMs!! <= now)
        assertEquals(crtSec * 1000L + 10 * day, estimated.dueMs)
    }

    @Test
    fun ankiLearningRelearningAndNewCardsMapToExpectedStates() {
        val base = Card(
            id = 1L, noteId = 1L, deckId = 1L, ord = 0, type = 0, queue = 0, due = 5L,
            interval = 0, easeFactor = 0, reps = 0, lapses = 0, originalDue = 0, originalDeckId = 0, flags = 0,
        )
        val fresh = AnkiScheduleMapper.fromAnki(base, crtSec, now)
        assertEquals(CardState.LEARNING, fresh.state)
        assertNull(fresh.stability)
        assertNull(fresh.lastReviewMs)
        assertEquals(now, fresh.dueMs)

        val learning = AnkiScheduleMapper.fromAnki(
            base.copy(type = 1, queue = 1, due = 1_800_000_500L, reps = 2),
            crtSec, now,
        )
        assertEquals(CardState.LEARNING, learning.state)
        assertEquals(1_800_000_500_000L, learning.dueMs)
        assertEquals(now, learning.lastReviewMs)

        val relearning = AnkiScheduleMapper.fromAnki(
            base.copy(type = 3, queue = 1, due = 1_800_000_500L, interval = 2, reps = 5, lapses = 2),
            crtSec, now,
        )
        assertEquals(CardState.RELEARNING, relearning.state)
        assertEquals(2.0, relearning.stability)
        assertEquals(1_800_000_500_000L, relearning.dueMs)
        assertEquals(2, relearning.lapses)
    }

    @Test
    fun ankiRevlogIsConvertedForStatisticsAndManualRowsAreIgnored() {
        val log = AnkiScheduleMapper.fromAnkiRevlog(
            Revlog(id = 1_800_000_000_123L, cardId = 5L, ease = 3, interval = 7, lastInterval = 3, factor = 2500, timeMs = 1500, type = 1),
        )
        assertNotNull(log)
        val valid = log!!
        assertEquals(Rating.GOOD, valid.rating)
        assertEquals(1_800_000_000_123L, valid.reviewedAtMs)
        assertEquals(1500L, valid.durationMs)
        assertEquals(CardState.REVIEW, valid.stateBefore)
        assertEquals(CardState.REVIEW, valid.stateAfter)
        assertEquals(7.0, valid.stability, 0.0001)
        assertNull(AnkiScheduleMapper.fromAnkiRevlog(
            Revlog(id = 1L, cardId = 1L, ease = 0, interval = 1, lastInterval = 0, factor = 0, timeMs = 0, type = 4),
        ))
    }

    @Test
    fun exportCardUsesAnkiSchedulingConventionsAndFsrsData() {
        val crtMs = 1_800_000_000_000L
        val reviewRow = ExportCardRow(
            id = 1L, noteId = 10L, deckId = 100L, ord = 0, suspended = false, createdAt = now,
            srs = SrsCard(
                state = CardState.REVIEW, step = 0, stability = 10.2, difficulty = 4.5,
                dueMs = crtMs + 10 * day, lastReviewMs = crtMs - 2 * day, reps = 4, lapses = 1,
            ),
        )
        val review = AnkiScheduleMapper.toExportCard(reviewRow, crtMs, 501L, 601L, 701L, now)
        assertEquals(2, review.type)
        assertEquals(2, review.queue)
        assertEquals(10L, review.due)
        assertEquals(10, review.interval)
        assertEquals(4, review.reps)
        assertEquals(1, review.lapses)
        assertEquals(AnkiScheduleMapper.easeFromDifficulty(4.5), review.easeFactor)
        assertTrue(review.dataJson.contains("\"s\":10.2") && review.dataJson.contains("\"d\":4.5"))

        val suspended = AnkiScheduleMapper.toExportCard(reviewRow.copy(suspended = true), crtMs, 501L, 601L, 701L, now)
        assertEquals(-1, suspended.queue)
        assertEquals(2, suspended.type)

        val newRow = ExportCardRow(
            id = 2L, noteId = 11L, deckId = 100L, ord = 0, suspended = false, createdAt = now,
            srs = SrsCard(state = CardState.LEARNING, step = 0, dueMs = now),
        )
        val fresh = AnkiScheduleMapper.toExportCard(newRow, crtMs, 502L, 602L, 701L, now)
        assertEquals(0, fresh.type)
        assertEquals(0, fresh.queue)
        assertEquals(0, fresh.reps)

        val learningRow = newRow.copy(
            srs = SrsCard(
                state = CardState.LEARNING, step = 0, stability = 1.2, difficulty = 5.0,
                dueMs = now + 600_000L, lastReviewMs = now, reps = 1,
            ),
        )
        val learning = AnkiScheduleMapper.toExportCard(learningRow, crtMs, 503L, 603L, 701L, now)
        assertEquals(1, learning.type)
        assertEquals(1, learning.queue)
        assertEquals((now + 600_000L) / 1000L, learning.due)
    }

    @Test
    fun extensionCodecRoundTripsProgressMappingsAliasesAndChoiceSpec() {
        val fields = listOf("Question", "A", "B", "C", "D", "Answers")
        val sample = listOf("Pick one", "one", "two", "three", "four", "B")
        val mapping = FieldMapping.guess("MCQ Quiz", false, fields, sample)
        assertEquals(CardLayout.CHOICE, mapping.layout)
        assertNotNull(mapping.choiceSpec)
        val config = PackageConfig(order = StudyOrder.SHUFFLED, customFields = true, frontKeys = setOf("WORD"))
        val ext = FicheExportExtension(
            exportedAtMs = 123456789L,
            noteTypes = listOf(FicheNoteTypeExtension("Pkg", "MCQ", fields, false, mapping)),
            cards = listOf(
                FicheCardProgress(
                    guid = "guid-1", ord = 0, suspended = true,
                    srs = SrsCard(
                        state = CardState.REVIEW, step = 0, stability = 12.5, difficulty = 4.25,
                        dueMs = 1_900_000_000_000L, lastReviewMs = 1_800_000_000_000L, reps = 6, lapses = 2,
                    ),
                ),
            ),
            revlogs = listOf(
                FicheRevlogExtension(
                    cardGuid = "guid-1", ord = 0,
                    log = ReviewLog(
                        rating = Rating.HARD, reviewedAtMs = 1_800_000_000_000L, durationMs = 2400L,
                        stateBefore = CardState.REVIEW, stateAfter = CardState.REVIEW,
                        stability = 12.5, difficulty = 4.25, dueMs = 1_900_000_000_000L,
                    ),
                ),
            ),
            packageConfigs = listOf(FichePackageConfigExtension("Pkg", "My Pkg", config)),
        )
        val decoded = FicheExtensionCodec.decode(FicheExtensionCodec.encode(ext))
        assertNotNull(decoded)
        assertEquals(ext.copy(version = 1), decoded)
        assertEquals(mapping.choiceSpec, decoded!!.noteTypes.single().mapping.choiceSpec)
        assertNull(FicheExtensionCodec.decode("{\"format\":\"other\",\"version\":1}"))
    }

    @Test
    fun storeCodecsRoundTripChoiceContentAndSpec() {
        val choice = ChoiceContent(
            options = listOf(ChoiceOption("A", "alpha"), ChoiceOption("B", "beta"), ChoiceOption("C", "gamma")),
            correctIndices = setOf(0, 2),
        )
        assertEquals(choice, FicheStore.decodeChoice(FicheStore.encodeChoice(choice)))
        assertEquals("", FicheStore.encodeChoice(null))
        assertNull(FicheStore.decodeChoice(""))
        val spec = app.fiche.render.ChoiceSpec(optionFields = listOf(1, 2), answerFields = listOf(3), optionLabels = listOf("A", "B"))
        assertEquals(spec, FicheStore.decodeChoiceSpec(FicheStore.encodeChoiceSpec(spec)))
        assertEquals("", FicheStore.encodeChoiceSpec(null))
        assertNull(FicheStore.decodeChoiceSpec(""))
    }
}
