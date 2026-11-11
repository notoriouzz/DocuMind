package nl.documind.app.study

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpelTest {
    private val uitdagingen = listOf(
        Uitdaging("lees1", "Lees 1 pagina", "PAGINA_GELEZEN", 1, 5, "lezen"),
        Uitdaging("lees5", "Lees 5 pagina's", "PAGINA_GELEZEN", 5, 15, "lezen"),
        Uitdaging("notitie1", "Maak een notitie", "NOTITIE", 1, 10),
        Uitdaging("bladwijzer1", "Zet een bladwijzer", "BLADWIJZER", 1, 5),
        Uitdaging("markeer1", "Markeer een woord", "MARKEERWOORD", 1, 5),
    )

    @Test
    fun levelsEnDrempels() {
        assertEquals(listOf(0, 100, 300, 600, 1000), (1..5).map { Spel.drempel(it) })
        assertEquals(1, Spel.level(0))
        assertEquals(1, Spel.level(99))
        assertEquals(2, Spel.level(100))
        assertEquals(4, Spel.level(999))
        assertEquals(5, Spel.level(1000))
    }

    @Test
    fun reeksTeltDoorTotGisteren() {
        assertEquals(3, Spel.reeks(setOf(8, 9, 10), vandaag = 10))
        assertEquals(3, Spel.reeks(setOf(8, 9, 10), vandaag = 11)) // vandaag nog niets: niet verbroken
        assertEquals(0, Spel.reeks(setOf(8, 9, 10), vandaag = 12))
        assertEquals(4, Spel.langsteReeks(setOf(1, 2, 3, 4, 8, 9)))
    }

    @Test
    fun uitdagingenPerDagVastEnMetEenLeesuitdaging() {
        val a = Spel.uitdagingenVan(uitdagingen, 20400)
        assertEquals(a, Spel.uitdagingenVan(uitdagingen, 20400))
        assertEquals(3, a.size)
        assertEquals(1, a.count { it.groep == "lezen" })
        assertEquals(3, a.map { it.id }.toSet().size)
    }

    @Test
    fun standUitTellingen() {
        val vandaag = 100
        val tellingen = listOf(
            DagTelling("PAGINA_GELEZEN", 98, 50, 50),
            DagTelling("PAGINA_GELEZEN", 99, 60, 60),
            DagTelling("NOTITIE", 100, 1, 10),
            DagTelling("UITDAGING", 100, 1, 10),
        )
        val s = Spel.stand(tellingen, uitdagingen, vandaag)
        assertEquals(130, s.totaalXp)
        assertEquals(2, s.level)
        assertEquals(30, s.xpInLevel)
        assertEquals(200, s.xpLevelGrootte)
        assertEquals(3, s.reeks)
        assertTrue(s.badges[Badge.BOEKENWURM] == true)
        assertTrue(s.badges[Badge.EERSTE_NOTITIE] == true)
        assertTrue(s.badges[Badge.REEKS_3] == true)
        assertFalse(s.badges[Badge.REEKS_7] == true)
        // Notitie-uitdaging van vandaag (als die erbij zit) is gehaald
        s.uitdagingen.filter { it.uitdaging.soort == "NOTITIE" }.forEach { assertTrue(it.klaar) }
    }

    @Test
    fun badgePlekkenGroeienMetLevel() {
        assertEquals(listOf(1, 1, 2, 2, 3, 3, 4, 4, 5, 5, 5), (1..11).map { Spel.badgePlekken(it) })
    }
}
