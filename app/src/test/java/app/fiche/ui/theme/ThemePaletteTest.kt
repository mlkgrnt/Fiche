package app.fiche.ui.theme

import androidx.compose.ui.graphics.luminance
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemePaletteTest {

    @Test
    fun lightAndDarkSchemesDifferInTone() {
        for (accent in ThemeAccent.entries) {
            val light = ThemePalette.light(accent)
            val dark = ThemePalette.dark(accent)
            assertTrue(accent.name, light.background.luminance() > 0.8f)
            assertTrue(accent.name, dark.background.luminance() < 0.2f)
            assertTrue(accent.name, light.primary.luminance() < dark.primary.luminance())
        }
    }

    @Test
    fun everyAccentHasItsOwnPrimary() {
        val primaries = ThemeAccent.entries.map { ThemePalette.light(it).primary }
        assertEquals(primaries.size, primaries.toSet().size)
    }

    @Test
    fun onColoursStayReadable() {
        for (accent in ThemeAccent.entries) {
            for (scheme in listOf(ThemePalette.light(accent), ThemePalette.dark(accent))) {
                assertTrue(accent.name, abs(scheme.onPrimary.luminance() - scheme.primary.luminance()) > 0.3f)
                assertTrue(accent.name, abs(scheme.onBackground.luminance() - scheme.background.luminance()) > 0.5f)
                assertTrue(
                    accent.name,
                    abs(scheme.onPrimaryContainer.luminance() - scheme.primaryContainer.luminance()) > 0.4f,
                )
                assertTrue(accent.name, abs(scheme.onSurfaceVariant.luminance() - scheme.surfaceVariant.luminance()) > 0.3f)
            }
        }
    }
}
