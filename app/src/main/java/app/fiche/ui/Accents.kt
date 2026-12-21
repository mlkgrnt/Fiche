package app.fiche.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import app.fiche.srs.Rating

/** True when the current Material color scheme is a dark one (background is dark). */
@Composable
fun isDarkScheme(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

/** Warning accent (amber) for 重置 / 困难 actions. */
@Composable
fun warningAccent(): Color = if (isDarkScheme()) Color(0xFFE0A44A) else Color(0xFFB26A00)

/** Success accent (green) for 已学会 / 简单 actions. */
@Composable
fun successAccent(): Color = if (isDarkScheme()) Color(0xFF7FC08F) else Color(0xFF2F7A48)

/** Accent colour used for one of the four rating buttons. */
@Composable
fun ratingAccent(rating: Rating): Color = when (rating) {
    Rating.AGAIN -> MaterialTheme.colorScheme.error
    Rating.HARD -> warningAccent()
    Rating.GOOD -> MaterialTheme.colorScheme.primary
    Rating.EASY -> successAccent()
}
