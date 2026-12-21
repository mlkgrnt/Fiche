package app.fiche.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Accent choices offered for the light scheme and for the dark scheme independently. */
enum class ThemeAccent(val seed: Long) {
    INDIGO(0xFF3D4A8A),
    TEAL(0xFF1E7C7C),
    GREEN(0xFF2F7A48),
    AMBER(0xFFA86400),
    ROSE(0xFFB03A5B),
    VIOLET(0xFF6E44B8),
    SKY(0xFF2C6FB8),
}

/**
 * Material 3 tonal colour schemes derived from each accent seed. Light and dark schemes are
 * generated separately from the same hue so every surface, container, outline and on-colour keeps
 * a consistent tonal relationship rather than only swapping the primary colour.
 */
object ThemePalette {

    fun light(accent: ThemeAccent): ColorScheme = light(accent.seed)

    fun dark(accent: ThemeAccent): ColorScheme = dark(accent.seed)

    fun light(seed: Long): ColorScheme {
        val (h, s, _) = hslOf(Color(seed))
        val primary = tone(h, s * 0.92f, 0.40f)
        val onPrimary = tone(h, 0.40f, 0.99f)
        val primaryContainer = tone(h, s * 0.45f, 0.90f)
        val onPrimaryContainer = tone(h, s * 0.60f, 0.16f)
        val secondary = tone(h, s * 0.32f, 0.38f)
        val secondaryContainer = tone(h, s * 0.28f, 0.90f)
        val tertiary = tone(h + 58f, s * 0.55f, 0.42f)
        val tertiaryContainer = tone(h + 58f, s * 0.42f, 0.90f)
        val background = tone(h, s * 0.16f, 0.965f)
        val onBackground = tone(h, 0.12f, 0.11f)
        val surfaceVariant = tone(h, s * 0.14f, 0.915f)
        val onSurfaceVariant = tone(h, 0.10f, 0.41f)
        val outline = tone(h, 0.10f, 0.70f)
        val outlineVariant = tone(h, 0.10f, 0.84f)
        return lightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            inversePrimary = tone(h, s * 0.65f, 0.80f),
            secondary = secondary,
            onSecondary = Color.White,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = tone(h, s * 0.45f, 0.15f),
            tertiary = tertiary,
            onTertiary = Color.White,
            tertiaryContainer = tertiaryContainer,
            onTertiaryContainer = tone(h + 58f, s * 0.55f, 0.18f),
            background = background,
            onBackground = onBackground,
            surface = background,
            onSurface = onBackground,
            surfaceVariant = surfaceVariant,
            onSurfaceVariant = onSurfaceVariant,
            surfaceTint = primary,
            inverseSurface = tone(h, 0.12f, 0.20f),
            inverseOnSurface = tone(h, 0.10f, 0.94f),
            error = Color(0xFFB3261E),
            onError = Color.White,
            errorContainer = Color(0xFFF9DEDC),
            onErrorContainer = Color(0xFF410E0B),
            outline = outline,
            outlineVariant = outlineVariant,
            scrim = Color.Black,
            surfaceBright = tone(h, s * 0.14f, 0.985f),
            surfaceDim = tone(h, s * 0.14f, 0.90f),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = tone(h, s * 0.13f, 0.955f),
            surfaceContainer = tone(h, s * 0.13f, 0.985f),
            surfaceContainerHigh = tone(h, s * 0.14f, 0.93f),
            surfaceContainerHighest = surfaceVariant,
        )
    }

    fun dark(seed: Long): ColorScheme {
        val (h, s, _) = hslOf(Color(seed))
        val primary = tone(h, s * 0.72f, 0.78f)
        val onPrimary = tone(h, s * 0.60f, 0.16f)
        val primaryContainer = tone(h, s * 0.45f, 0.28f)
        val onPrimaryContainer = tone(h, s * 0.40f, 0.90f)
        val secondary = tone(h, s * 0.28f, 0.80f)
        val secondaryContainer = tone(h, s * 0.28f, 0.25f)
        val tertiary = tone(h + 58f, s * 0.48f, 0.78f)
        val tertiaryContainer = tone(h + 58f, s * 0.40f, 0.27f)
        val background = tone(h, s * 0.12f, 0.075f)
        val onBackground = tone(h, 0.08f, 0.92f)
        val surfaceVariant = tone(h, s * 0.12f, 0.17f)
        val onSurfaceVariant = tone(h, 0.08f, 0.70f)
        val outline = tone(h, 0.08f, 0.48f)
        val outlineVariant = tone(h, 0.08f, 0.28f)
        return darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            inversePrimary = tone(h, s * 0.90f, 0.40f),
            secondary = secondary,
            onSecondary = tone(h, s * 0.30f, 0.15f),
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = tone(h, s * 0.30f, 0.88f),
            tertiary = tertiary,
            onTertiary = tone(h + 58f, 0.40f, 0.16f),
            tertiaryContainer = tertiaryContainer,
            onTertiaryContainer = tone(h + 58f, s * 0.40f, 0.88f),
            background = background,
            onBackground = onBackground,
            surface = background,
            onSurface = onBackground,
            surfaceVariant = surfaceVariant,
            onSurfaceVariant = onSurfaceVariant,
            surfaceTint = primary,
            inverseSurface = tone(h, 0.08f, 0.92f),
            inverseOnSurface = tone(h, 0.08f, 0.16f),
            error = Color(0xFFF2B8B5),
            onError = Color(0xFF601410),
            errorContainer = Color(0xFF8C1D18),
            onErrorContainer = Color(0xFFF9DEDC),
            outline = outline,
            outlineVariant = outlineVariant,
            scrim = Color.Black,
            surfaceBright = tone(h, s * 0.12f, 0.24f),
            surfaceDim = background,
            surfaceContainerLowest = tone(h, s * 0.12f, 0.06f),
            surfaceContainerLow = tone(h, s * 0.12f, 0.095f),
            surfaceContainer = tone(h, s * 0.12f, 0.12f),
            surfaceContainerHigh = tone(h, s * 0.12f, 0.155f),
            surfaceContainerHighest = tone(h, s * 0.12f, 0.19f),
        )
    }

    /** Hue/saturation/lightness of [color]: hue in 0..360, saturation and lightness in 0..1. */
    fun hslOf(color: Color): Triple<Float, Float, Float> {
        val r = color.red
        val g = color.green
        val b = color.blue
        val max = max(r, max(g, b))
        val min = min(r, min(g, b))
        val l = (max + min) / 2f
        val d = max - min
        val s = if (d == 0f) 0f else d / (1f - abs(2f * l - 1f))
        val h = when {
            d == 0f -> 0f
            max == r -> 60f * (((g - b) / d) % 6f)
            max == g -> 60f * ((b - r) / d + 2f)
            else -> 60f * ((r - g) / d + 4f)
        }
        return Triple(if (h < 0f) h + 360f else h, s.coerceIn(0f, 1f), l)
    }

    private fun tone(h: Float, s: Float, l: Float): Color {
        val hue = ((h % 360f) + 360f) % 360f
        val sat = s.coerceIn(0f, 1f)
        val lig = l.coerceIn(0f, 1f)
        val c = (1f - abs(2f * lig - 1f)) * sat
        val x = c * (1f - abs((hue / 60f) % 2f - 1f))
        val m = lig - c / 2f
        val (r, g, b) = when {
            hue < 60f -> Triple(c, x, 0f)
            hue < 120f -> Triple(x, c, 0f)
            hue < 180f -> Triple(0f, c, x)
            hue < 240f -> Triple(0f, x, c)
            hue < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return Color(r + m, g + m, b + m)
    }
}

