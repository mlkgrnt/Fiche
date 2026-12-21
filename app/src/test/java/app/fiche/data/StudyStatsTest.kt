package app.fiche.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class StudyStatsTest {

    private val zone: ZoneId = ZoneId.of("UTC")
    private val now = at(21, 20)

    private fun at(day: Int, hour: Int = 12, minute: Int = 0): Long =
        LocalDateTime.of(2026, 12, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun dayStart(day: Int): Long =
        LocalDate.of(2026, 12, day).atStartOfDay(zone).toInstant().toEpochMilli()

    private fun daysFromNow(days: Int): Long =
        LocalDate.of(2026, 12, 21).plusDays(days.toLong()).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()

    private fun compute(
        events: List<ReviewEvent>,
        dues: List<Long> = emptyList(),
        newAvailable: Int = 0,
        historyDays: Int = 30,
        forecastDays: Int = 30,
    ): StudyStats = StudyStatsCalculator.compute(
        events = events,
        reviewedCardDues = dues,
        newAvailable = newAvailable,
        now = now,
        zone = zone,
        historyDays = historyDays,
        forecastDays = forecastDays,
    )

    @Test
    fun todaySplitsNewCardsFromReviewsAndCountsRepsSeparately() {
        val events = listOf(
            ReviewEvent(1, at(20, 9)),      // card 1 learned yesterday
            ReviewEvent(2, at(21, 9)),      // card 2 first seen today
            ReviewEvent(2, at(21, 9, 5)),   // same-day re-rating still counts as "new" today
            ReviewEvent(1, at(21, 18)),     // reviews of a previously learned card
            ReviewEvent(1, at(21, 18, 30)),
        )
        val stats = compute(events, newAvailable = 7)

        assertEquals(1, stats.todayNew)
        assertEquals(1, stats.todayReviewed)
        assertEquals(4, stats.todayReps)
        assertEquals(2, stats.totalLearned)
        assertEquals(5, stats.totalReviews)
        assertEquals(7, stats.newAvailable)

        assertEquals(30, stats.activity.size)
        assertEquals(dayStart(21), stats.activity.last().dayStart)
        val yesterday = stats.activity[stats.activity.size - 2]
        assertEquals(dayStart(20), yesterday.dayStart)
        assertEquals(1, yesterday.newLearned)
        assertEquals(0, yesterday.reviewed)
        assertEquals(1, yesterday.reps)
    }

    @Test
    fun forecastRollsOverdueIntoTodayAndCutsAtHorizon() {
        val dues = listOf(
            at(15, 10),   // overdue → today's bucket, and already due now
            at(21, 23),   // later today → today's bucket, not due yet
            at(22, 8),    // tomorrow
            at(22, 20),   // tomorrow
            at(23, 6),    // +2 days
            at(25, 12),   // +4 days
            at(31, 12),      // 10 days out
            daysFromNow(39), // beyond the 30-day horizon
        )
        val stats = compute(emptyList(), dues, forecastDays = 30)

        assertEquals(30, stats.forecast.size)
        assertEquals(dayStart(21), stats.forecast[0].dayStart)
        assertEquals(2, stats.forecast[0].count)
        assertEquals(2, stats.forecast[1].count)
        assertEquals(1, stats.forecast[2].count)
        assertEquals(1, stats.forecast[4].count)
        assertEquals(1, stats.forecast[10].count)
        assertEquals(7, stats.forecastTotal)
        assertTrue(stats.forecast.drop(11).all { it.count == 0 })
        assertEquals(1, stats.dueNow)
    }

    @Test
    fun forecastHorizonCanBeShortened() {
        val dues = listOf(at(21, 23), at(24, 12), at(30, 12))
        val stats = compute(emptyList(), dues, forecastDays = 7)
        assertEquals(7, stats.forecast.size)
        assertEquals(1, stats.forecast[0].count)
        assertEquals(1, stats.forecast[3].count)
        assertEquals(2, stats.forecastTotal)
    }

    @Test
    fun streakCountsConsecutiveDaysAndToleratesAnUnreviewedToday() {
        val fourDays = listOf(at(18), at(19), at(20), at(21)).map { ReviewEvent(1, it) }
        assertEquals(4, compute(fourDays).streakDays)

        // No review yet today: yesterday's streak is still alive until the day ends.
        assertEquals(3, compute(fourDays.dropLast(1)).streakDays)

        // A missed day breaks the streak; today starts a fresh one.
        val withGap = listOf(at(18), at(19), at(21)).map { ReviewEvent(1, it) }
        assertEquals(1, compute(withGap).streakDays)

        assertEquals(0, compute(emptyList()).streakDays)
    }

    @Test
    fun historyWindowFillsQuietDaysWithZeros() {
        val events = listOf(
            ReviewEvent(1, at(1)),     // 20 days ago
            ReviewEvent(2, at(21)),
        )
        val week = compute(events, historyDays = 7)
        assertEquals(7, week.activity.size)
        assertTrue(week.activity.dropLast(1).all { it.newLearned == 0 && it.reviewed == 0 && it.reps == 0 })
        assertEquals(1, week.activity.last().newLearned)
        assertEquals(dayStart(21), week.activity.last().dayStart)
        assertTrue(week.activity.zipWithNext().all { (a, b) -> a.dayStart < b.dayStart })
        assertEquals(2, week.totalLearned)

        val month = compute(events, historyDays = 30)
        assertEquals(30, month.activity.size)
        val old = month.activity.first { it.dayStart == dayStart(1) }
        assertEquals(1, old.newLearned)
        assertEquals(0, old.reviewed)
    }

    @Test
    fun repeatedReviewsOfLearnedCardsCountOncePerDay() {
        val events = listOf(
            ReviewEvent(9, at(10, 8)),
            ReviewEvent(9, at(21, 8)),
            ReviewEvent(9, at(21, 9)),
            ReviewEvent(9, at(21, 10)),
        )
        val stats = compute(events)
        val today = stats.activity.last()
        assertEquals(0, today.newLearned)
        assertEquals(1, today.reviewed)
        assertEquals(3, today.reps)
    }
}
