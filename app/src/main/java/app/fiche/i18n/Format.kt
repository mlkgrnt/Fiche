package app.fiche.i18n

import java.util.Locale
import kotlin.math.abs
import kotlin.math.round

/**
 * Compact "time until due" label shared by every language file: "1分钟", "1 min", "1 мин" …
 * Unit words are passed in with whatever spacing the language needs (English units start with a
 * space, CJK units do not).
 */
internal fun formatIntervalText(
    intervalMs: Long,
    now: String,
    lessThanMinute: String,
    minute: String,
    hour: String,
    day: String,
    month: String,
    year: String,
    decimalSep: Char = '.',
): String {
    fun decimal(value: Double): String {
        val text = String.format(Locale.US, "%.1f", value).trimEnd('0').trimEnd('.')
        return if (decimalSep == '.') text else text.replace('.', decimalSep)
    }

    val minutes = intervalMs / 60_000.0
    return when {
        intervalMs <= 0 -> now
        minutes < 1 -> lessThanMinute
        minutes < 60 -> {
            val rounded = round(minutes)
            if (abs(minutes - rounded) < 0.05) "${rounded.toLong()}$minute" else "${decimal(minutes)}$minute"
        }
        minutes < 24 * 60 -> {
            val hours = minutes / 60
            val rounded = round(hours)
            if (hours < 24) {
                if (abs(hours - rounded) < 0.05) "${rounded.toLong()}$hour" else "${decimal(hours)}$hour"
            } else {
                "1$day"
            }
        }
        else -> {
            val days = intervalMs / 86_400_000.0
            when {
                days < 60 -> "${round(days).toLong()}$day"
                days < 365 -> "${decimal(days / 30.44)}$month"
                else -> "${decimal(days / 365.25)}$year"
            }
        }
    }
}

/** Joins non-empty segments with the given separator. */
internal fun joinNonBlank(separator: String, vararg parts: String?): String =
    parts.filterNot { it.isNullOrBlank() }.joinToString(separator)

/** Builds a sentence like "a、b and c" with the language's list separator and final conjunction. */
internal fun joinSentence(items: List<String>, separator: String, lastSeparator: String): String = when (items.size) {
    0 -> ""
    1 -> items[0]
    else -> items.dropLast(1).joinToString(separator) + lastSeparator + items.last()
}
