package app.fiche.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdaterTest {

    @Test
    fun compareVersionsHandlesDottedNumbers() {
        assertTrue(Updater.compareVersions("0.6.0", "0.5.0") > 0)
        assertTrue(Updater.compareVersions("0.5.0", "0.6.0") < 0)
        assertEquals(0, Updater.compareVersions("0.6.0", "0.6.0"))
        assertEquals(0, Updater.compareVersions("0.6", "0.6.0"))
        assertTrue(Updater.compareVersions("0.10.0", "0.9.9") > 0)
        assertTrue(Updater.compareVersions("1.0.0", "0.99.99") > 0)
    }

    @Test
    fun compareVersionsIgnoresPrefixAndPrereleaseSuffix() {
        assertEquals(0, Updater.compareVersions("v0.6.0", "0.6.0"))
        assertEquals(0, Updater.compareVersions("0.6.0-rc.2", "0.6.0"))
        assertTrue(Updater.compareVersions("0.7.0-beta.1", "0.6.0") > 0)
        assertTrue(Updater.compareVersions("0.6.1-rc.1", "0.6.0") > 0)
    }

    @Test
    fun normalizeVersionStripsLeadingV() {
        assertEquals("0.6.0", Updater.normalizeVersion("v0.6.0"))
        assertEquals("0.6.0", Updater.normalizeVersion("V0.6.0"))
        assertEquals("0.6.0", Updater.normalizeVersion(" 0.6.0 "))
        assertEquals("0.6.0", Updater.normalizeVersion("0.6.0"))
    }

    @Test
    fun userAgentFollowsGitHubRequirement() {
        assertEquals("Fiche/0.6.0 (Android)", Updater.userAgent("0.6.0"))
    }

    @Test
    fun repoPointsAtFiche() {
        assertEquals("mlkgrnt", Repo.OWNER)
        assertEquals("Fiche", Repo.NAME)
        assertEquals("https://github.com/mlkgrnt/Fiche", Repo.URL)
        assertEquals("https://api.github.com/repos/mlkgrnt/Fiche/releases/latest", Repo.LATEST_API)
    }
}
