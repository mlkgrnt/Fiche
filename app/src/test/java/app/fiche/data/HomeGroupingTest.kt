package app.fiche.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeGroupingTest {

    private fun deck(name: String, total: Int = 10, due: Int = 4, newCards: Int = 2, id: Long = name.hashCode().toLong()) =
        DeckSummary(id = id, name = name, total = total, due = due, newCards = newCards)

    @Test
    fun deckPathPartsSplitPackageVolumeAndLeaf() {
        val spanish = deck("西语速通 ELE A1A2::A1::V_01 Lección 1")
        assertEquals("西语速通 ELE A1A2", spanish.packageName)
        assertEquals("A1::V_01 Lección 1", spanish.pathInPackage)
        assertEquals("A1", spanish.volumeName)
        assertEquals("西语速通 ELE A1A2::A1", spanish.volumeKey)
        assertNull(spanish.pathInVolume)
        assertEquals("V_01 Lección 1", spanish.leafName)

        val nested = deck("Pkg::A1::Unit 1::V_01")
        assertEquals("A1", nested.volumeName)
        assertEquals("Unit 1", nested.pathInVolume)
        assertEquals("Pkg::A1", nested.volumeKey)

        val directChild = deck("Pkg::Extra")
        assertNull(directChild.volumeName)
        assertNull(directChild.volumeKey)
        assertNull(directChild.pathInVolume)
        assertEquals("Extra", directChild.pathInPackage)

        val top = deck("Pkg")
        assertNull(top.pathInPackage)
        assertNull(top.volumeName)
        assertNull(top.pathInVolume)
    }

    @Test
    fun decksAreGroupedIntoVolumesInsidePackage() {
        val decks = listOf(
            deck("西语速通 ELE A1A2::A2::V_01", total = 5, due = 1, newCards = 3, id = 1),
            deck("西语速通 ELE A1A2::A1::V_02", total = 20, due = 7, newCards = 11, id = 2),
            deck("西语速通 ELE A1A2::A1::V_01", total = 30, due = 2, newCards = 13, id = 3),
        )
        val groups = groupByPackage(decks)
        assertEquals(1, groups.size)
        val pkg = groups[0]
        assertEquals("西语速通 ELE A1A2", pkg.name)
        assertFalse(pkg.isSingleDeck)
        assertTrue(pkg.decks.isEmpty())
        assertEquals(listOf("A1", "A2"), pkg.volumes.map { it.name })
        assertEquals(listOf(3L, 2L), pkg.volumes[0].decks.map { it.id })
        assertEquals(50, pkg.volumes[0].total)
        assertEquals(55, pkg.total)
        assertEquals(9, pkg.volumes[0].due)
        assertEquals(10, pkg.due)
        assertEquals(24, pkg.volumes[0].newCards)
        assertEquals(27, pkg.newCards)
        assertEquals("西语速通 ELE A1A2::A1", pkg.volumes[0].key)
        assertEquals(3, pkg.allDecks.size)
    }

    @Test
    fun directDecksAndVolumesCanCoexist() {
        val decks = listOf(
            deck("Pkg::Extra", id = 1),
            deck("Pkg::A1::V_01", id = 2),
            deck("Pkg::A1::V_02", id = 3),
        )
        val pkg = groupByPackage(decks).single()
        assertEquals(listOf(1L), pkg.decks.map { it.id })
        assertEquals(1, pkg.volumes.size)
        assertEquals(listOf(2L, 3L), pkg.volumes[0].decks.map { it.id })
        assertEquals(3, pkg.allDecks.size)
        assertFalse(pkg.isSingleDeck)
    }

    @Test
    fun singleDeckPackageNeedsNoFold() {
        val pkg = groupByPackage(listOf(deck("Solo", id = 9))).single()
        assertTrue(pkg.isSingleDeck)
        assertTrue(pkg.volumes.isEmpty())
        assertEquals(listOf(9L), pkg.decks.map { it.id })
    }

    @Test
    fun packagesAreSortedCaseInsensitively() {
        val names = groupByPackage(
            listOf(deck("zeta::D1", id = 1), deck("Alpha::D2", id = 2), deck("beta::D3", id = 3))
        ).map { it.name }
        assertEquals(listOf("Alpha", "beta", "zeta"), names)
    }
}
