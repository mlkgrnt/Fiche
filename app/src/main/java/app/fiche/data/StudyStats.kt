package app.fiche.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** One row of `revlogs`: which card was rated and when (epoch ms). */
data class ReviewEvent(val cardId: Long, val reviewedAt: Long)

/** Activity of one local calendar day. */
data class DayActivity(
    /** Local midnight of the day, epoch ms. */
    val dayStart: Long,
    /** Cards whose very first review happened on this day. */
    val newLearned: Int,
    /** Distinct cards reviewed on this day that had already been learned before it. */
    val reviewed: Int,
    /** Total ratings (review log rows) recorded on this day. */
    val reps: Int,
)

/** One bucket of the upcoming-review forecast (a local calendar day). */
data class ForecastDay(
    val dayStart: Long,
    val count: Int,
)

/**
 * Everything the 统计 tab shows, derived locally from `revlogs` and the FSRS-6 due dates on
 * `cards` — no schedule maths happens in the UI.
 */
data class StudyStats(
    /** Cards first reviewed today. */
    val todayNew: Int,
    /** Distinct already-learned cards reviewed again today. */
    val todayReviewed: Int,
    /** Ratings recorded today (first reviews included). */
    val todayReps: Int,
    /** Learned, non-suspended cards that are due now (due ≤ now). */
    val dueNow: Int,
    /** Non-suspended cards that have never been reviewed (available to learn). */
    val newAvailable: Int,
    /** All review log rows. */
    val totalReviews: Int,
    /** Distinct cards that have been reviewed at least once. */
    val totalLearned: Int,
    /** Consecutive days with at least one review, ending today (or yesterday if today is empty). */
    val streakDays: Int,
    /** Oldest → newest, length = requested history days, last entry is today. */
    val activity: List<DayActivity>,
    /** Today → today + forecastDays - 1; overdue learned cards roll into today's bucket. */
    val forecast: List<ForecastDay>,
) {
    val forecastTotal: Int get() = forecast.sumOf { it.count }
}

/**
 * Pure, timezone-aware aggregation of review history for the 统计 tab. Kept free of Android
 * classes so it can be unit tested on the JVM with a fixed [ZoneId] and clock.
 */
object StudyStatsCalculator {

    fun compute(
        events: List<ReviewEvent>,
        reviewedCardDues: List<Long>,
        newAvailable: Int,
        now: Long,
        zone: ZoneId,
        historyDays: Int = 30,
        forecastDays: Int = 30,
    ): StudyStats {
        val history = historyDays.coerceAtLeast(1)
        val horizon = forecastDays.coerceAtLeast(1)
        val today = dayOf(now, zone)
        val firstDay = today.minusDays((history - 1).toLong())

        val firstReviewDay = HashMap<Long, LocalDate>()
        for (event in events) {
            val day = dayOf(event.reviewedAt, zone)
            val known = firstReviewDay[event.cardId]
            if (known == null || day < known) firstReviewDay[event.cardId] = day
        }

        val reviewDays = HashSet<LocalDate>()
        val dayCards = HashMap<LocalDate, HashSet<Long>>()
        val dayReps = HashMap<LocalDate, Int>()
        for (event in events) {
            val day = dayOf(event.reviewedAt, zone)
            reviewDays.add(day)
            dayReps[day] = (dayReps[day] ?: 0) + 1
            if (day >= firstDay && day <= today) {
                dayCards.getOrPut(day) { HashSet() }.add(event.cardId)
            }
        }

        val activity = ArrayList<DayActivity>(history)
        for (i in 0 until history) {
            val day = firstDay.plusDays(i.toLong())
            val cards = dayCards[day]
            var fresh = 0
            var reviewed = 0
            if (cards != null) {
                for (cardId in cards) {
                    if (firstReviewDay[cardId] == day) fresh++ else reviewed++
                }
            }
            activity.add(
                DayActivity(
                    dayStart = dayStartMs(day, zone),
                    newLearned = fresh,
                    reviewed = reviewed,
                    reps = dayReps[day] ?: 0,
                )
            )
        }
        val todayActivity = activity.last()

        var streak = 0
        var cursor = if (today in reviewDays) today else today.minusDays(1)
        if (cursor in reviewDays) {
            while (cursor in reviewDays) {
                streak++
                cursor = cursor.minusDays(1)
            }
        }

        val buckets = HashMap<LocalDate, Int>()
        for (due in reviewedCardDues) {
            val day = dayOf(due, zone)
            when {
                day <= today -> buckets[today] = (buckets[today] ?: 0) + 1
                day < today.plusDays(horizon.toLong()) -> buckets[day] = (buckets[day] ?: 0) + 1
            }
        }
        val forecast = ArrayList<ForecastDay>(horizon)
        for (i in 0 until horizon) {
            val day = today.plusDays(i.toLong())
            forecast.add(ForecastDay(dayStartMs(day, zone), buckets[day] ?: 0))
        }

        return StudyStats(
            todayNew = todayActivity.newLearned,
            todayReviewed = todayActivity.reviewed,
            todayReps = todayActivity.reps,
            dueNow = reviewedCardDues.count { it <= now },
            newAvailable = newAvailable,
            totalReviews = events.size,
            totalLearned = firstReviewDay.size,
            streakDays = streak,
            activity = activity,
            forecast = forecast,
        )
    }

    private fun dayOf(ms: Long, zone: ZoneId): LocalDate =
        Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()

    private fun dayStartMs(day: LocalDate, zone: ZoneId): Long =
        day.atStartOfDay(zone).toInstant().toEpochMilli()
}
