package app.fiche.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// "Fiche" palette: warm paper, ink, and a single indigo accent — a quiet index-card feel.
private val Paper = Color(0xFFFBF8F3)
private val PaperRaised = Color(0xFFFFFFFF)
private val Ink = Color(0xFF1F1D1A)
private val InkMuted = Color(0xFF6B655C)
private val Accent = Color(0xFF3D4A8A)
private val AccentSoft = Color(0xFFE3E6F4)

private val NightPaper = Color(0xFF161513)
private val NightRaised = Color(0xFF201E1B)
private val NightInk = Color(0xFFEDE9E2)
private val NightInkMuted = Color(0xFFA39C91)
private val NightAccent = Color(0xFFA9B4F0)
private val NightAccentSoft = Color(0xFF2A2F4C)

private val LightColors = lightColorScheme(
    primary = Accent,
    onPrimary = Color.White,
    primaryContainer = AccentSoft,
    onPrimaryContainer = Color(0xFF1B2350),
    secondary = Color(0xFF5C6150),
    onSecondary = Color.White,
    background = Paper,
    onBackground = Ink,
    surface = Paper,
    onSurface = Ink,
    surfaceVariant = Color(0xFFEFEAE0),
    onSurfaceVariant = InkMuted,
    surfaceContainer = PaperRaised,
    surfaceContainerLow = Paper,
    surfaceContainerHigh = Color(0xFFF4F0E8),
    outline = Color(0xFFB6AEA0),
    outlineVariant = Color(0xFFE2DBD0),
)

private val DarkColors = darkColorScheme(
    primary = NightAccent,
    onPrimary = Color(0xFF1A2045),
    primaryContainer = NightAccentSoft,
    onPrimaryContainer = Color(0xFFDDE1FF),
    secondary = Color(0xFFB9BFA8),
    onSecondary = Color(0xFF22281A),
    background = NightPaper,
    onBackground = NightInk,
    surface = NightPaper,
    onSurface = NightInk,
    surfaceVariant = Color(0xFF2A2723),
    onSurfaceVariant = NightInkMuted,
    surfaceContainer = NightRaised,
    surfaceContainerLow = NightPaper,
    surfaceContainerHigh = Color(0xFF2B2824),
    outline = Color(0xFF6E685E),
    outlineVariant = Color(0xFF34302A),
)

private val FicheTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Medium,
        fontSize = 56.sp,
        lineHeight = 62.sp,
        letterSpacing = (-1).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Medium,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.3).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Medium,
        fontSize = 28.sp,
        lineHeight = 34.sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Medium,
        fontSize = 23.sp,
        lineHeight = 29.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 19.sp,
        lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 1.2.sp,
    ),
)

private fun Typography.withFontFamily(family: FontFamily): Typography = Typography(
    displayLarge = displayLarge.copy(fontFamily = family),
    displayMedium = displayMedium.copy(fontFamily = family),
    displaySmall = displaySmall.copy(fontFamily = family),
    headlineLarge = headlineLarge.copy(fontFamily = family),
    headlineMedium = headlineMedium.copy(fontFamily = family),
    headlineSmall = headlineSmall.copy(fontFamily = family),
    titleLarge = titleLarge.copy(fontFamily = family),
    titleMedium = titleMedium.copy(fontFamily = family),
    titleSmall = titleSmall.copy(fontFamily = family),
    bodyLarge = bodyLarge.copy(fontFamily = family),
    bodyMedium = bodyMedium.copy(fontFamily = family),
    bodySmall = bodySmall.copy(fontFamily = family),
    labelLarge = labelLarge.copy(fontFamily = family),
    labelMedium = labelMedium.copy(fontFamily = family),
    labelSmall = labelSmall.copy(fontFamily = family),
)

/** Typography used for card content (study cards), independent of the app UI font. */
val LocalCardTypography = staticCompositionLocalOf { FicheTypography }

@Composable
fun FicheTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accent: ThemeAccent = ThemeAccent.INDIGO,
    uiFontFamily: FontFamily? = null,
    cardFontFamily: FontFamily? = null,
    content: @Composable () -> Unit,
) {
    val uiTypography = if (uiFontFamily == null) {
        FicheTypography
    } else {
        FicheTypography.withFontFamily(uiFontFamily)
    }
    val cardTypography = if (cardFontFamily == null) {
        FicheTypography
    } else {
        FicheTypography.withFontFamily(cardFontFamily)
    }
    val scheme = remember(darkTheme, accent) {
        if (darkTheme) ThemePalette.dark(accent) else ThemePalette.light(accent)
    }
    CompositionLocalProvider(LocalCardTypography provides cardTypography) {
        MaterialTheme(
            colorScheme = scheme,
            typography = uiTypography,
            content = content,
        )
    }
}
