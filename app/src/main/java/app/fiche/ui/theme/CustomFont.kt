package app.fiche.ui.theme

import android.graphics.Typeface
import android.graphics.fonts.Font
import androidx.compose.ui.text.font.FontFamily
import java.io.File

/** A user-imported font: original file name plus the Compose family built from it. */
data class CustomFontUi(
    val name: String,
    val family: FontFamily,
)

/** Where the custom font is applied: app UI, card content, or both. */
data class FontScope(
    val ui: Boolean = true,
    val cards: Boolean = true,
)

/**
 * Loads a user-imported font file. Returns null when the file is missing, not an sfnt font, or
 * cannot be parsed — callers then fall back to the system default font.
 */
fun loadCustomFontFamily(file: File): FontFamily? {
    if (!file.isFile || file.length() == 0L) return null
    if (!hasFontSignature(file)) return null
    return try {
        val font = Font.Builder(file).build()
        val androidFamily = android.graphics.fonts.FontFamily.Builder(font).build()
        val typeface = Typeface.CustomFallbackBuilder(androidFamily).build()
        FontFamily(typeface)
    } catch (t: Throwable) {
        null
    }
}

/** Cheap header check so renamed text files are rejected before touching the font parser. */
private fun hasFontSignature(file: File): Boolean {
    val header = ByteArray(4)
    val read = runCatching { file.inputStream().use { it.read(header) } }.getOrDefault(-1)
    if (read < 4) return false
    // TrueType (0x00010000), Apple TrueType ('true', 'ttcf'), OpenType CFF ('OTTO').
    val tag = String(header, Charsets.US_ASCII)
    if (tag == "OTTO" || tag == "true" || tag == "ttcf" || tag == "ttf ") return true
    return header[0].toInt() == 0 && header[1].toInt() == 1 && header[2].toInt() == 0 && header[3].toInt() == 0
}
