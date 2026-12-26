package app.fiche.i18n

import app.fiche.srs.Rating
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class StringsTest {

    @Test
    fun allFiveLanguagesAreRegistered() {
        assertEquals(5, AllStrings.byLanguage.size)
        assertEquals(AppLanguage.entries.toSet(), AllStrings.byLanguage.keys)
    }

    @Test
    fun everyLanguageHasNonBlankBasics() {
        for ((language, strings) in AllStrings.byLanguage) {
            val basics = listOf(
                strings.back, strings.settings, strings.navDecks, strings.navStats, strings.navSettings,
                strings.importApkg, strings.showAnswer, strings.statsTitle, strings.updatesTitle,
                strings.themeFollowSystem, strings.themeLight, strings.themeDark,
                strings.allPackages, strings.choiceHint, strings.choiceMultipleHint, strings.choiceSubmit,
                strings.choiceResult(true, "A"), strings.choiceResult(false, "A"),
                strings.statProgressImported, strings.statReviewsAdded, strings.ficheProgressBadge,
                strings.restoreBackupButton, strings.exportAnkiButton, strings.exportAnkiHint,
                strings.exportPackageAnkiButton, strings.ankiExported(1, 1), strings.restorePreparing,
                strings.restoreConfirmTitle, strings.restoreConfirmBody(1, 1, 1), strings.restoreConfirm,
                strings.restoreDone(1, 1), strings.restoreFailed("x"), strings.sectionCloud,
                strings.cloudBody, strings.openAnkiWeb, strings.openAnkiHub, strings.importAnkiPackage,
            )
            assertTrue(language.name, basics.all { it.isNotBlank() })
            for (rating in Rating.entries) {
                assertTrue(language.name, strings.ratingLabel(rating).isNotBlank())
            }
        }
    }

    @Test
    fun translatedLanguagesDifferFromEnglish() {
        assertNotEquals(EnStrings.back, FrStrings.back)
        assertNotEquals(EnStrings.back, RuStrings.back)
        assertNotEquals(EnStrings.back, EsStrings.back)
        assertNotEquals(EnStrings.settings, ZhStrings.settings)
    }

    @Test
    fun intervalLabelsUseEachLanguagesUnits() {
        assertEquals("1分钟", ZhStrings.interval(60_000L))
        assertEquals("1 min", EnStrings.interval(60_000L))
        assertEquals("2 j", FrStrings.interval(2 * 86_400_000L))
        assertEquals("2 дн.", RuStrings.interval(2 * 86_400_000L))
        assertEquals("1,5 h", FrStrings.interval(5_400_000L))
        assertEquals("now", EnStrings.interval(0L))
    }

    @Test
    fun followSystemMapsLanguageCodesAndFallsBackToEnglish() {
        assertSame(FrStrings, AllStrings.forChoice(null, "fr-CA"))
        assertSame(RuStrings, AllStrings.forChoice(null, "RU"))
        assertSame(EnStrings, AllStrings.forChoice(null, "de"))
        assertSame(EsStrings, AllStrings.forChoice(AppLanguage.ES, "fr"))
        assertSame(ZhStrings, AllStrings.forLanguage(AppLanguage.ZH))
    }

    @Test
    fun chineseCopyUsesTheUnifiedDeckTerm() {
        assertEquals("卡组", ZhStrings.navDecks)
        assertTrue(ZhStrings.resetDialogTitle.contains("卡组"))
    }
}
