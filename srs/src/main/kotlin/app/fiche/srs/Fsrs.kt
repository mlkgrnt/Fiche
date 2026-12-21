package app.fiche.srs

import kotlin.math.E
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToLong
import kotlin.random.Random

/** The four review buttons, with the same numeric values used by FSRS / Anki. */
enum class Rating(val value: Int, val label: String, val shortLabel: String) {
    AGAIN(1, "重来", "Again"),
    HARD(2, "困难", "Hard"),
    GOOD(3, "良好", "Good"),
    EASY(4, "简单", "Easy");

    companion object {
        fun of(value: Int): Rating = entries.first { it.value == value }
    }
}

/** Learning states, numbered like FSRS (1 = learning, 2 = review, 3 = relearning). */
enum class CardState(val value: Int) {
    LEARNING(1),
    REVIEW(2),
    RELEARNING(3);

    companion object {
        fun of(value: Int): CardState = entries.firstOrNull { it.value == value } ?: LEARNING
    }
}

/**
 * Scheduling state of one card. [stability] and [difficulty] are null until the card is first
 * reviewed (a brand-new card). Times are UTC epoch milliseconds.
 */
data class SrsCard(
    val state: CardState = CardState.LEARNING,
    /** Index into the learning / relearning steps; 0 for review-state cards. */
    val step: Int = 0,
    /** Days until retrievability drops to 90 % (FSRS stability). Null for unseen cards. */
    val stability: Double? = null,
    /** FSRS difficulty, 1..10. Null for unseen cards. */
    val difficulty: Double? = null,
    val dueMs: Long,
    val lastReviewMs: Long? = null,
    val reps: Int = 0,
    val lapses: Int = 0,
)

/** One graded review, kept for stats and for replaying history. */
data class ReviewLog(
    val rating: Rating,
    val reviewedAtMs: Long,
    val durationMs: Long?,
    val stateBefore: CardState,
    val stateAfter: CardState,
    val stability: Double,
    val difficulty: Double,
    val dueMs: Long,
)

data class ReviewOutcome(val card: SrsCard, val log: ReviewLog)

/** One button's preview on the study screen. */
data class IntervalPreview(
    val rating: Rating,
    val dueMs: Long,
    val intervalMs: Long,
    val isDayLong: Boolean,
    val label: String,
)

/**
 * FSRS-6 scheduler, ported from the reference implementation (open-spaced-repetition/py-fsrs,
 * `fsrs/scheduler.py`, MIT). Only the algorithm and its 21 default parameters are reproduced;
 * there is no optimizer here yet, the weights are the published defaults.
 *
 * Fuzzing is off by default so previews and tests are deterministic; pass `enableFuzzing = true`
 * for Anki-like jitter on review-state intervals.
 */
class FsrsScheduler(
    val parameters: DoubleArray = DEFAULT_PARAMETERS,
    val desiredRetention: Double = 0.9,
    val learningStepsSeconds: List<Long> = listOf(60, 600),
    val relearningStepsSeconds: List<Long> = listOf(600),
    val maximumIntervalDays: Int = 36500,
    val enableFuzzing: Boolean = false,
    /**
     * Optional user-defined fixed intervals (in seconds) per rating button. When a rating is
     * present here its due date is `now + seconds` regardless of what FSRS computed; the memory
     * state (stability / difficulty / state) still comes from FSRS. `null` = pure FSRS.
     */
    val customIntervals: Map<Rating, Long>? = null,
    private val random: Random = Random.Default,
) {
    private val decay: Double = -parameters[20]
    private val factor: Double = 0.9.pow(1.0 / decay) - 1.0

    init {
        require(parameters.size == 21) { "FSRS-6 expects 21 parameters, got ${parameters.size}" }
        require(desiredRetention in 0.0..1.0) { "desiredRetention out of range: $desiredRetention" }
    }

    /** Probability of recalling a card at [nowMs]; 0 for cards never reviewed. */
    fun retrievability(card: SrsCard, nowMs: Long): Double {
        val last = card.lastReviewMs ?: return 0.0
        val stability = card.stability ?: return 0.0
        val elapsedDays = max(0L, (nowMs - last) / DAY_MS)
        return (1.0 + factor * elapsedDays / stability).pow(decay)
    }

    /** Schedules [card] after grading it [rating]; [card] itself is not mutated. */
    fun review(card: SrsCard, rating: Rating, nowMs: Long, durationMs: Long? = null): ReviewOutcome =
        reviewInternal(card, rating, nowMs, durationMs, allowFuzz = true)

    /**
     * What the four buttons would do to [card] right now, without consuming fuzz randomness.
     * Returned in AGAIN, HARD, GOOD, EASY order.
     */
    fun preview(card: SrsCard, nowMs: Long): List<IntervalPreview> =
        Rating.entries.map { rating ->
            val outcome = reviewInternal(card, rating, nowMs, durationMs = null, allowFuzz = false)
            val interval = max(0L, outcome.card.dueMs - nowMs)
            IntervalPreview(
                rating = rating,
                dueMs = outcome.card.dueMs,
                intervalMs = interval,
                isDayLong = interval >= DAY_MS,
                label = formatInterval(interval),
            )
        }

    private fun reviewInternal(
        card: SrsCard,
        rating: Rating,
        nowMs: Long,
        durationMs: Long?,
        allowFuzz: Boolean,
    ): ReviewOutcome {
        val lastReview = card.lastReviewMs
        val daysSinceLastReview = if (lastReview != null) (nowMs - lastReview) / DAY_MS else null

        var state = card.state
        var step = card.step
        var stability = card.stability
        var difficulty = card.difficulty
        var nextIntervalMs: Long

        when (state) {
            CardState.LEARNING -> {
                if (stability == null || difficulty == null) {
                    stability = initialStability(rating)
                    difficulty = initialDifficulty(rating, clamp = true)
                } else if (daysSinceLastReview != null && daysSinceLastReview < 1) {
                    stability = shortTermStability(stability, rating)
                    difficulty = nextDifficulty(difficulty, rating)
                } else {
                    stability = nextStability(difficulty, stability, retrievability(card, nowMs), rating)
                    difficulty = nextDifficulty(difficulty, rating)
                }

                val steps = learningStepsSeconds
                if (steps.isEmpty() || (step >= steps.size && rating != Rating.AGAIN)) {
                    state = CardState.REVIEW
                    step = 0
                    nextIntervalMs = reviewIntervalMs(stability)
                } else {
                    when (rating) {
                        Rating.AGAIN -> {
                            step = 0
                            nextIntervalMs = steps[0] * 1000L
                        }
                        Rating.HARD -> {
                            val sec = when {
                                step == 0 && steps.size == 1 -> steps[0] * 1.5
                                step == 0 -> (steps[0] + steps[1]) / 2.0
                                step < steps.size -> steps[step].toDouble()
                                else -> steps.last().toDouble()
                            }
                            nextIntervalMs = (sec * 1000.0).roundToLong()
                        }
                        Rating.GOOD -> {
                            if (step + 1 == steps.size) {
                                state = CardState.REVIEW
                                step = 0
                                nextIntervalMs = reviewIntervalMs(stability)
                            } else {
                                step += 1
                                nextIntervalMs = steps[step] * 1000L
                            }
                        }
                        Rating.EASY -> {
                            state = CardState.REVIEW
                            step = 0
                            nextIntervalMs = reviewIntervalMs(stability)
                        }
                    }
                }
            }

            CardState.REVIEW -> {
                check(stability != null && difficulty != null) { "review-state card without stability/difficulty" }
                stability = if (daysSinceLastReview != null && daysSinceLastReview < 1) {
                    shortTermStability(stability, rating)
                } else {
                    nextStability(difficulty, stability, retrievability(card, nowMs), rating)
                }
                difficulty = nextDifficulty(difficulty, rating)

                nextIntervalMs = if (rating == Rating.AGAIN) {
                    val steps = relearningStepsSeconds
                    if (steps.isEmpty()) {
                        reviewIntervalMs(stability)
                    } else {
                        state = CardState.RELEARNING
                        step = 0
                        steps[0] * 1000L
                    }
                } else {
                    reviewIntervalMs(stability)
                }
            }

            CardState.RELEARNING -> {
                check(stability != null && difficulty != null) { "relearning card without stability/difficulty" }
                if (daysSinceLastReview != null && daysSinceLastReview < 1) {
                    stability = shortTermStability(stability, rating)
                    difficulty = nextDifficulty(difficulty, rating)
                } else {
                    stability = nextStability(difficulty, stability, retrievability(card, nowMs), rating)
                    difficulty = nextDifficulty(difficulty, rating)
                }

                val steps = relearningStepsSeconds
                if (steps.isEmpty() || (step >= steps.size && rating != Rating.AGAIN)) {
                    state = CardState.REVIEW
                    step = 0
                    nextIntervalMs = reviewIntervalMs(stability)
                } else {
                    when (rating) {
                        Rating.AGAIN -> {
                            step = 0
                            nextIntervalMs = steps[0] * 1000L
                        }
                        Rating.HARD -> {
                            val sec = when {
                                step == 0 && steps.size == 1 -> steps[0] * 1.5
                                step == 0 -> (steps[0] + steps[1]) / 2.0
                                step < steps.size -> steps[step].toDouble()
                                else -> steps.last().toDouble()
                            }
                            nextIntervalMs = (sec * 1000.0).roundToLong()
                        }
                        Rating.GOOD -> {
                            if (step + 1 == steps.size) {
                                state = CardState.REVIEW
                                step = 0
                                nextIntervalMs = reviewIntervalMs(stability)
                            } else {
                                step += 1
                                nextIntervalMs = steps[step] * 1000L
                            }
                        }
                        Rating.EASY -> {
                            state = CardState.REVIEW
                            step = 0
                            nextIntervalMs = reviewIntervalMs(stability)
                        }
                    }
                }
            }
        }

        if (allowFuzz && enableFuzzing && state == CardState.REVIEW && customIntervals?.get(rating) == null) {
            nextIntervalMs = fuzzedInterval(nextIntervalMs)
        }
        customIntervals?.get(rating)?.let { seconds -> nextIntervalMs = max(0L, seconds) * 1000L }

        val dueMs = nowMs + nextIntervalMs
        val stateBefore = card.state
        val newCard = card.copy(
            state = state,
            step = step,
            stability = stability,
            difficulty = difficulty,
            dueMs = dueMs,
            lastReviewMs = nowMs,
            reps = card.reps + 1,
            lapses = card.lapses + if (rating == Rating.AGAIN && stateBefore != CardState.LEARNING) 1 else 0,
        )
        val log = ReviewLog(
            rating = rating,
            reviewedAtMs = nowMs,
            durationMs = durationMs,
            stateBefore = stateBefore,
            stateAfter = state,
            stability = stability,
            difficulty = difficulty,
            dueMs = dueMs,
        )
        return ReviewOutcome(newCard, log)
    }

    // ------------------------------------------------------------------ formulas (py-fsrs parity)

    private fun initialStability(rating: Rating): Double =
        max(parameters[rating.value - 1], STABILITY_MIN)

    private fun initialDifficulty(rating: Rating, clamp: Boolean): Double {
        val d = parameters[4] - exp(parameters[5] * (rating.value - 1)) + 1.0
        return if (clamp) clampDifficulty(d) else d
    }

    private fun nextDifficulty(difficulty: Double, rating: Rating): Double {
        val arg1 = initialDifficulty(Rating.EASY, clamp = false)
        val deltaDifficulty = -(parameters[6] * (rating.value - 3))
        val linearDamping = (10.0 - difficulty) * deltaDifficulty / 9.0
        val arg2 = difficulty + linearDamping
        val reverted = parameters[7] * arg1 + (1.0 - parameters[7]) * arg2
        return clampDifficulty(reverted)
    }

    private fun shortTermStability(stability: Double, rating: Rating): Double {
        var increase = exp(parameters[17] * (rating.value - 3 + parameters[18])) *
            stability.pow(-parameters[19])
        if (rating != Rating.AGAIN) increase = max(increase, 1.0)
        return max(stability * increase, STABILITY_MIN)
    }

    private fun nextStability(
        difficulty: Double,
        stability: Double,
        retrievability: Double,
        rating: Rating,
    ): Double {
        val next = if (rating == Rating.AGAIN) {
            val forgetLong = parameters[11] * difficulty.pow(-parameters[12]) *
                ((stability + 1.0).pow(parameters[13]) - 1.0) *
                exp((1.0 - retrievability) * parameters[14])
            val forgetShort = stability / exp(parameters[17] * parameters[18])
            min(forgetLong, forgetShort)
        } else {
            val hardPenalty = if (rating == Rating.HARD) parameters[15] else 1.0
            val easyBonus = if (rating == Rating.EASY) parameters[16] else 1.0
            stability * (
                1.0 + exp(parameters[8]) * (11.0 - difficulty) * stability.pow(-parameters[9]) *
                    (exp((1.0 - retrievability) * parameters[10]) - 1.0) * hardPenalty * easyBonus
                )
        }
        return max(next, STABILITY_MIN)
    }

    private fun reviewIntervalMs(stability: Double): Long {
        val raw = (stability / factor) * (desiredRetention.pow(1.0 / decay) - 1.0)
        // Python's round() (half to even) on the positive value, matching the reference.
        val days = kotlin.math.floor(raw + 0.5).toInt().let { rounded ->
            if (raw - kotlin.math.floor(raw) == 0.5 && rounded % 2 != 0) rounded - 1 else rounded
        }
        val clampedDays = min(max(days, 1), maximumIntervalDays)
        return clampedDays * DAY_MS
    }

    private fun fuzzedInterval(intervalMs: Long): Long {
        val days = (intervalMs / DAY_MS).toInt()
        if (days < 2) return intervalMs
        val factor = when {
            days < 7 -> 0.15
            days < 20 -> 0.10
            else -> 0.05
        }
        val delta = max(1, (days * factor).toInt())
        val minDays = max(2, days - delta)
        val maxDays = min(maximumIntervalDays, days + delta)
        val fuzzed = random.nextInt(minDays, maxDays + 1)
        return fuzzed * DAY_MS
    }

    private fun clampDifficulty(d: Double): Double = min(max(d, 1.0), 10.0)

    companion object {
        const val DAY_MS: Long = 24L * 60L * 60L * 1000L
        const val STABILITY_MIN: Double = 0.001

        /** FSRS-6 default weights. */
        val DEFAULT_PARAMETERS: DoubleArray = doubleArrayOf(
            0.212, 1.2931, 2.3065, 8.2956, 6.4133, 0.8334, 3.0194, 0.001, 1.8722, 0.1666,
            0.796, 1.4835, 0.0614, 0.2629, 1.6483, 0.6014, 1.8729, 0.5425, 0.0912, 0.0658, 0.1542,
        )

        /**
         * Compact interval label for rating buttons: "1分钟", "10分钟", "1天", "3天", "1.2月", "1.5年", "<1分钟".
         */
        fun formatInterval(intervalMs: Long): String {
            val minutes = intervalMs / 60_000.0
            return when {
                intervalMs <= 0 -> "现在"
                minutes < 1 -> "<1分钟"
                minutes < 60 -> {
                    val rounded = minutes.roundToLong()
                    if (kotlin.math.abs(minutes - rounded) < 0.05) "${rounded}分钟"
                    else {
                        val formatted = "%.1f".format(minutes)
                        "${if (formatted.endsWith(".0")) formatted.dropLast(2) else formatted}分钟"
                    }
                }
                minutes < 24 * 60 -> {
                    val hours = minutes / 60
                    if (hours < 24) "${formatHours(hours)}小时" else "1天"
                }
                else -> {
                    val days = intervalMs / DAY_MS.toDouble()
                    when {
                        days < 60 -> "${days.roundToLong()}天"
                        days < 365 -> "%.1f月".format(days / 30.44)
                        else -> "%.1f年".format(days / 365.25)
                    }
                }
            }
        }

        private fun formatHours(hours: Double): String =
            if (kotlin.math.abs(hours - hours.roundToLong()) < 0.05) "${hours.roundToLong()}"
            else "%.1f".format(hours).trimEnd('0').trimEnd('.')
    }
}
