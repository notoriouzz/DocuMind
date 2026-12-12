package nl.documind.app.ui.viewer

import org.junit.Assert.assertEquals
import org.junit.Test

class LeesmodusTest {
    @Test
    fun regelsWordenAlineasEnKoppenApart() {
        val tekst = """
            AFDELING 3.1 AANWIJZING VAN RIJKSWATEREN
            Artikel 3.1 (aanwijzing van rijkswateren)
            1. Rijkswateren zijn de watersystemen of onderdelen daarvan, bedoeld
            in bijlage II.
            2. Het beheer omvat ook de ondersteu-
            nende kunstwerken.
        """.trimIndent()
        assertEquals(
            listOf(
                "AFDELING 3.1 AANWIJZING VAN RIJKSWATEREN",
                "Artikel 3.1 (aanwijzing van rijkswateren)",
                "1. Rijkswateren zijn de watersystemen of onderdelen daarvan, bedoeld in bijlage II.",
                "2. Het beheer omvat ook de ondersteunende kunstwerken.",
            ),
            Leesmodus.alineas(tekst)
        )
    }

    @Test
    fun artikelkopOverTweeRegelsBlijftEenKop() {
        val tekst = "Artikel 10.1 (overleg bestuursorgaan voorafgaand aan voorberei-\ndingsbesluit)\nHet bevoegde bestuursorgaan voert\noverleg."
        assertEquals(
            listOf("Artikel 10.1 (overleg bestuursorgaan voorafgaand aan voorbereidingsbesluit)", "Het bevoegde bestuursorgaan voert overleg."),
            Leesmodus.alineas(tekst)
        )
    }

    @Test
    fun voorgelezenZinWordtInAlineaGevonden() {
        val alinea = "Eerste zin hier. Rijkswateren zijn de  watersystemen of onderdelen daarvan. Slot."
        val zin = "Rijkswateren zijn de watersystemen of onderdelen daarvan."
        assertEquals(listOf("0 Rijkswateren zijn de  watersystemen of onderdelen daarvan."), gemarkeerd(listOf(alinea), zin, -1))
        assertEquals(listOf("0 watersystemen"), gemarkeerd(listOf(alinea), zin, 3))
        assertEquals(emptyList<String>(), gemarkeerd(listOf(alinea), "Deze zin staat er niet in.", 0))
        assertEquals(emptyList<String>(), gemarkeerd(listOf(alinea), "", -1))
    }

    @Test
    fun woordWordtOokInDeVolgendeAlineaGevonden() {
        val alineas = listOf("Het bevoegd gezag wijst aan:", "a. water;", "Het bevoegd gezag beslist over b. lucht.")
        val zin = "a. water; Het bevoegd gezag beslist over b. lucht."
        assertEquals(listOf("1 water;"), gemarkeerd(alineas, zin, 1))
        assertEquals(listOf("2 gezag"), gemarkeerd(alineas, zin, 4))
        // Zelfde begin als de eerste alinea: de plek met de meeste gelijke woorden telt
        assertEquals(listOf("2 beslist"), gemarkeerd(alineas, "Het bevoegd gezag beslist over b. lucht.", 3))
        assertEquals(listOf("1 a. water;", "2 Het bevoegd gezag beslist over b. lucht."), gemarkeerd(alineas, zin, -1))
    }

    private fun gemarkeerd(alineas: List<String>, zin: String, woord: Int) =
        voorleesBereiken(alineas, zin, woord).map { (a, r) -> "$a ${alineas[a].substring(r)}" }
}
