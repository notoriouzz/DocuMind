package nl.documind.app.ui.viewer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoorlezerTest {
    @Test
    fun korteTekstBlijftHeelZonderRegeleinden() {
        assertEquals(
            listOf("Artikel 1 Allen die zich in Nederland bevinden, zijn vrij."),
            Voorlezer.knip("Artikel 1\nAllen die zich in Nederland\nbevinden, zijn vrij.", 4000)
        )
    }

    @Test
    fun afbrekingsstreepjeWordtHersteld() {
        assertEquals(listOf("ondersteunende kunstwerken."), Voorlezer.knip("ondersteu-\nnende kunstwerken.", 4000))
    }

    @Test
    fun tekstWordtInZinnenVerdeeld() {
        val tekst = "Artikel 1.\nDit is de eerste zin van dit artikel over water. Dit is de tweede zin, ook lang genoeg hier;\nen dit is het derde deel van de opsomming hier."
        assertEquals(
            listOf(
                "Artikel 1. Dit is de eerste zin van dit artikel over water.", // "Artikel 1." is te kort: samen met de volgende
                "Dit is de tweede zin, ook lang genoeg hier;",
                "en dit is het derde deel van de opsomming hier.",
            ),
            Voorlezer.zinnen(tekst, 4000)
        )
        assertTrue(Voorlezer.zinnen("  \n ", 4000).isEmpty())
    }

    @Test
    fun langeTekstWordtBijZinseindeGeknipt() {
        val zin = "Dit is een zin van precies tien woorden lang hier. "
        val stukken = Voorlezer.knip(zin.repeat(100), 1000)
        assertTrue(stukken.all { it.length <= 1000 })
        assertTrue(stukken.dropLast(1).all { it.endsWith(".") })
        assertEquals(zin.repeat(100).trim().replace(" ", ""), stukken.joinToString(" ").replace(" ", ""))
    }
}
