package app.fiche.srs

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FsrsTest {

    private val scheduler = FsrsScheduler(enableFuzzing = false)
    private val t0 = 1_767_258_000_000L // 2026-01-01T09:00:00Z
    private val sec = 1_000L
    private val day = 86_400_000L

    private fun assertClose(expected: Double, actual: Double?, eps: Double = 1e-4) {
        assertTrue(actual != null && abs(expected - actual) <= eps, "expected $expected but was $actual")
    }

    @Test
    fun newCardPreviewsMatchReferenceFsrs() {
        val card = SrsCard(dueMs = t0)
        val previews = scheduler.preview(card, t0)
        assertEquals(listOf("1分钟", "5.5分钟", "10分钟", "8天"), previews.map { it.label })
        assertEquals(listOf(60_000L, 330_000L, 600_000L, 8 * day), previews.map { it.intervalMs })
        assertEquals(
            listOf(CardState.LEARNING, CardState.LEARNING, CardState.LEARNING, CardState.REVIEW),
            previews.map { scheduler.review(card, it.rating, t0).card.state },
        )

        val easy = scheduler.review(card, Rating.EASY, t0)
        assertEquals(CardState.REVIEW, easy.card.state)
        assertClose(8.2956, easy.card.stability, 1e-3)
        assertClose(1.0, easy.card.difficulty)
        assertEquals(t0 + 8 * day, easy.card.dueMs)
        assertEquals(1, easy.card.reps)
        assertEquals(0, easy.card.lapses)

        val firstAgain = scheduler.review(card, Rating.AGAIN, t0)
        assertEquals(CardState.LEARNING, firstAgain.card.state)
        assertEquals(0, firstAgain.card.step)
        assertClose(0.212, firstAgain.card.stability)
        assertClose(6.4133, firstAgain.card.difficulty)
        assertEquals(t0 + 60 * sec, firstAgain.card.dueMs)
    }

    @Test
    fun eightReviewSequenceMatchesReferenceImplementation() {
        // Same sequence as generated with py-fsrs 6.x Scheduler(enable_fuzzing=False):
        // Good, Good(+10m), Good(+1d), Easy(+7d), Hard(+20d), Again(+21d), Good(+10m), Good(+1d)
        val steps = listOf(
            Triple(Rating.GOOD, 0L, 600L),
            Triple(Rating.GOOD, 600L, 2 * 86_400L + 600L),
            Triple(Rating.GOOD, 86_400L + 600L, 8 * 86_400L + 600L),
            Triple(Rating.EASY, 7 * 86_400L + 600L, 55 * 86_400L + 600L),
            Triple(Rating.HARD, 20 * 86_400L, 95 * 86_400L),
            Triple(Rating.AGAIN, 21 * 86_400L, 21 * 86_400L + 600L),
            Triple(Rating.GOOD, 21 * 86_400L + 600L, 24 * 86_400L + 600L),
            Triple(Rating.GOOD, 22 * 86_400L, 25 * 86_400L),
        )
        val expected = listOf(
            // state, step, stability, difficulty
            listOf("LEARNING", "1", "2.3065", "2.118104"),
            listOf("REVIEW", "0", "2.3065", "2.111214"),
            listOf("REVIEW", "0", "7.319186", "2.104331"),
            listOf("REVIEW", "0", "48.099309", "1.0"),
            listOf("REVIEW", "0", "74.500738", "4.010609"),
            listOf("RELEARNING", "0", "2.8932", "8.016556"),
            listOf("REVIEW", "0", "2.8932", "8.003768"),
            listOf("REVIEW", "0", "2.8932", "7.990993"),
        )

        var card = SrsCard(dueMs = t0)
        var reviews = 0
        steps.forEachIndexed { index, (rating, atSec, dueSec) ->
            val now = t0 + atSec * sec
            val outcome = scheduler.review(card, rating, now, durationMs = 1500)
            card = outcome.card
            reviews++
            val row = expected[index]
            assertEquals(CardState.valueOf(row[0]), card.state, "state at step ${index + 1}")
            assertEquals(row[1].toInt(), card.step, "step at step ${index + 1}")
            assertClose(row[2].toDouble(), card.stability)
            assertClose(row[3].toDouble(), card.difficulty)
            assertEquals(t0 + dueSec * sec, card.dueMs, "due at step ${index + 1}")
            assertEquals(reviews, card.reps)
            assertEquals(now, outcome.log.reviewedAtMs)
            assertEquals(rating, outcome.log.rating)
            assertEquals(1500L, outcome.log.durationMs)
            assertEquals(card.dueMs, outcome.log.dueMs)
        }
        assertEquals(1, card.lapses)
        assertTrue(card.lastReviewMs == t0 + 22 * day)
    }

    @Test
    fun previewDoesNotConsumeFuzzAndFuzzKeepsIntervalNearby() {
        val fuzzy = FsrsScheduler(enableFuzzing = true, random = kotlin.random.Random(7))
        val reviewCard = SrsCard(
            state = CardState.REVIEW, step = 0, stability = 50.0, difficulty = 5.0,
            dueMs = t0, lastReviewMs = t0 - 50 * day,
        )
        // 50 d stability, graded Good right on time: R=0.9 -> S' ~ 134 d -> 4.4 months
        val baseDays = (fuzzy.preview(reviewCard, t0).first { it.rating == Rating.GOOD }.intervalMs / day).toInt()
        assertTrue(baseDays in 130..138, "base Good interval was $baseDays days")
        repeat(20) {
            val outcome = fuzzy.review(reviewCard, Rating.GOOD, t0)
            val days = (outcome.card.dueMs - t0) / day
            assertTrue(days in (baseDays - 7)..(baseDays + 7), "fuzzed interval $days days out of range")
            assertTrue(days >= 2, "fuzzing must never go below 2 days")
        }
    }

    @Test
    fun retrievabilityFollowsForgettingCurve() {
        val card = SrsCard(
            state = CardState.REVIEW, stability = 10.0, difficulty = 5.0,
            dueMs = t0 + 10 * day, lastReviewMs = t0,
        )
        assertClose(1.0, scheduler.retrievability(card, t0), 1e-9)
        assertClose(0.9, scheduler.retrievability(card, t0 + 10 * day), 1e-9)
        assertTrue(scheduler.retrievability(card, t0 + 60 * day) < 0.8)
        assertEquals(0.0, scheduler.retrievability(SrsCard(dueMs = t0), t0))
    }

    @Test
    fun formatIntervalLabels() {
        assertEquals("现在", FsrsScheduler.formatInterval(0))
        assertEquals("<1分钟", FsrsScheduler.formatInterval(30_000))
        assertEquals("1分钟", FsrsScheduler.formatInterval(60_000))
        assertEquals("10分钟", FsrsScheduler.formatInterval(600_000))
        assertEquals("1.5小时", FsrsScheduler.formatInterval(90 * 60_000))
        assertEquals("1天", FsrsScheduler.formatInterval(day))
        assertEquals("12天", FsrsScheduler.formatInterval(12 * day))
        assertEquals("2.0月", FsrsScheduler.formatInterval(61 * day))
        assertEquals("1.2年", FsrsScheduler.formatInterval(430 * day))
    }

    @Test
    fun customIntervalsOverridePreviewAndSchedule() {
        val custom = mapOf(
            Rating.AGAIN to 120L,
            Rating.HARD to 300L,
            Rating.GOOD to 900L,
            Rating.EASY to 3 * 86_400L,
        )
        val fixed = FsrsScheduler(enableFuzzing = false, customIntervals = custom)
        val card = SrsCard(dueMs = t0)

        val previews = fixed.preview(card, t0)
        assertEquals(listOf("2分钟", "5分钟", "15分钟", "3天"), previews.map { it.label })
        assertEquals(listOf(120_000L, 300_000L, 900_000L, 3 * day), previews.map { it.intervalMs })
        assertEquals(listOf(t0 + 120_000L, t0 + 300_000L, t0 + 900_000L, t0 + 3 * day), previews.map { it.dueMs })

        val easy = fixed.review(card, Rating.EASY, t0)
        assertEquals(t0 + 3 * day, easy.card.dueMs)
        assertEquals(easy.card.dueMs, easy.log.dueMs)
        // FSRS memory state is still computed as usual.
        assertClose(8.2956, easy.card.stability, 1e-3)
        assertEquals(CardState.REVIEW, easy.card.state)

        val good = fixed.review(card, Rating.GOOD, t0)
        assertEquals(t0 + 900_000L, good.card.dueMs)
        assertEquals(CardState.LEARNING, good.card.state)

        // Review-state cards: custom interval wins over FSRS interval and over relearning steps.
        val review = SrsCard(
            state = CardState.REVIEW, step = 0, stability = 50.0, difficulty = 5.0,
            dueMs = t0, lastReviewMs = t0 - 50 * day,
        )
        val again = fixed.review(review, Rating.AGAIN, t0)
        assertEquals(t0 + 120_000L, again.card.dueMs)
        assertEquals(CardState.RELEARNING, again.card.state)
        val hard = fixed.review(review, Rating.HARD, t0)
        assertEquals(t0 + 300_000L, hard.card.dueMs)
        assertEquals(0, hard.card.lapses)

        // Without customIntervals the scheduler behaves exactly like before.
        val plain = FsrsScheduler(enableFuzzing = false)
        assertEquals(t0 + 8 * day, plain.review(card, Rating.EASY, t0).card.dueMs)
    }
}
