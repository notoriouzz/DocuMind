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
}
