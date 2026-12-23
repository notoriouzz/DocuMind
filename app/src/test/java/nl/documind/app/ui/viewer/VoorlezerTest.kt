package nl.documind.app.ui.viewer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoorlezerTest {
    @Test
    fun korteTekstBlijftHeelZonderRegeleinden() {
        assertEquals(
            listOf("Artikel 1 Allen die zich in Nederland bevinden, zijn vrij."),
            Voorleestekst.knip("Artikel 1\nAllen die zich in Nederland\nbevinden, zijn vrij.", 4000)
        )
    }

    @Test
    fun afbrekingsstreepjeWordtHersteld() {
        assertEquals(listOf("ondersteunende kunstwerken."), Voorleestekst.knip("ondersteu-\nnende kunstwerken.", 4000))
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
            Voorleestekst.zinnen(tekst, 4000)
        )
        assertTrue(Voorleestekst.zinnen("  \n ", 4000).isEmpty())
    }

    @Test
    fun woordenKrijgenTijdNaarHunLengte() {
        // 1000 samples stilte, 9000 geluid, 1000 stilte
        val samples = FloatArray(11_000) { if (it in 1000 until 10_000) 0.5f else 0f }
        val begin = IngebouwdeStem.woordBegin(listOf("De", "rijkswateren,", "in", "2024"), samples, 22_050)
        assertEquals(1000, begin[0])
        assertEquals(begin.sorted(), begin)
        assertTrue("lang woord duurt langer dan kort", begin[2] - begin[1] > 4 * (begin[1] - begin[0]))
        assertTrue("jaartal duurt langer dan 'in'", 10_000 - begin[3] > 3 * (begin[3] - begin[2]))
        assertTrue(IngebouwdeStem.woordBegin(listOf("Stil"), FloatArray(0), 22_050).isEmpty())
        // Een hoorbare pauze na de komma: "in" begint precies erna
        val metPauze = FloatArray(11_000) { if (it in 1000 until 6000 || it in 9000 until 11_000) 0.5f else 0f }
        assertEquals(9000, IngebouwdeStem.woordBegin(listOf("De", "rijkswateren,", "in", "2024"), metPauze, 22_050)[2])
    }

    @Test
    fun langeTekstWordtBijZinseindeGeknipt() {
        val zin = "Dit is een zin van precies tien woorden lang hier. "
        val stukken = Voorleestekst.knip(zin.repeat(100), 1000)
        assertTrue(stukken.all { it.length <= 1000 })
        assertTrue(stukken.dropLast(1).all { it.endsWith(".") })
        assertEquals(zin.repeat(100).trim().replace(" ", ""), stukken.joinToString(" ").replace(" ", ""))
    }
}
