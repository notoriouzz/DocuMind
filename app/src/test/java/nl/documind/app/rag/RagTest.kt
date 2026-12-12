package nl.documind.app.rag

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RagTest {
    @Test
    fun termenUitVraag() {
        val t = Ophalen.termen("Wat zegt artikel 4.24 over vergunningen?")
        assertEquals(listOf("\"4 24\"", "\"artik*\"", "\"vergunni*\""), t.map { it.fts })
        assertEquals(3.0, t.first().gewicht, 0.0)
        assertTrue(Ophalen.termen("Wat is dat?").isEmpty())
        assertEquals("\"4 24\" OR \"artik*\"", Ophalen.ftsVraag(t.take(2)))
    }

    @Test
    fun vraagNoemtTitelVanDocument() {
        val t = Ophalen.termen("Wanneer treden de artikelen van het Omgevingsbesluit in werking?")
        assertTrue(Ophalen.noemtTitel(t, "Omgevingsbesluit stb-2018-290"))
        assertTrue(!Ophalen.noemtTitel(t, "Aanvullingsbesluit stb-2020-400"))
    }

    @Test
    fun stamHaaltMeervoudEraf() {
        assertEquals("vergunni", Ophalen.stam("vergunningen"))
        assertEquals("advise", Ophalen.stam("adviseert"))
        assertTrue("adviseur".startsWith(Ophalen.stam("adviseert")))
        assertEquals("water", Ophalen.stam("water"))
    }

    /** matchinfo 'pcnalx' voor 2 termen, 2 kolommen (context, tekst). */
    private fun info(n: Int, tfTekst: IntArray, dfTekst: IntArray, tfKop: IntArray = intArrayOf(0, 0), lengte: Int = 400): IntArray {
        val p = tfTekst.size; val c = 2
        val uit = mutableListOf(p, c, n, 5, 400, 5, lengte)
        for (t in 0 until p) {
            uit += listOf(tfKop[t], tfKop[t], if (tfKop[t] > 0) 1 else 0)   // kolom 0: context
            uit += listOf(tfTekst[t], tfTekst[t] * 3, dfTekst[t])              // kolom 1: tekst
        }
        return uit.toIntArray()
    }

    @Test
    fun zeldzaamWoordEnBeideTermenTellenZwaarder() {
        val gewichten = listOf(1.0, 1.0)
        // term 0 is zeldzaam (in 2 van de 1000 stukken), term 1 komt overal voor
        val zeldzaam = Ophalen.score(info(1000, intArrayOf(1, 0), intArrayOf(2, 900)), gewichten)
        val gewoon = Ophalen.score(info(1000, intArrayOf(0, 1), intArrayOf(2, 900)), gewichten)
        val beide = Ophalen.score(info(1000, intArrayOf(1, 1), intArrayOf(2, 900)), gewichten)
        assertTrue(zeldzaam > gewoon)
        assertTrue(beide > zeldzaam)
        // Hetzelfde woord in de kop telt zwaarder dan alleen in de tekst
        val inKop = Ophalen.score(info(1000, intArrayOf(1, 0), intArrayOf(2, 900), tfKop = intArrayOf(1, 0)), gewichten)
        assertTrue(inKop > zeldzaam)
    }

    @Test
    fun bronnenEnPaginaverwijzingen() {
        val bronnen = listOf(Bron(3, 11, 11), Bron(3, 40, 41))
        val opgeslagen = Bronvraag.bewaar(bronnen)
        assertEquals("3:11:11;3:40:41", opgeslagen)
        assertEquals(bronnen, Bronvraag.lees(opgeslagen))
        assertEquals(setOf(1, 2), Bronvraag.genoemd("Dat mag [1]. Ook hier [1, 2]."))
        assertEquals("Dat mag (p. 12). Zie ook (p. 12, p. 41–42) en [9].", Bronvraag.metPaginas("Dat mag [1]. Zie ook [1, 2] en [9].", bronnen))
    }

    @Test
    fun berichtBevatGenummerdeFragmentenEnVraag() {
        val b = Bronvraag.bericht("Wat geldt?", listOf(Fragment(1, "Omgevingsbesluit", 9, 9, "Artikel 4.24", " Tekst A ", 1.0)))
        assertEquals("Fragmenten:\n\n[1] Omgevingsbesluit, p. 10 (Artikel 4.24)\nTekst A\n\nVraag: Wat geldt?", b)
    }

    @Test
    fun paginaBerichtHeeftDeTekstErbij() {
        assertEquals("Tekst van deze pagina:\nArtikel 1\n\nVraag: Wat geldt?", Bronvraag.paginaBericht(" Wat geldt? ", "Artikel 1\n"))
        assertEquals("Wat staat er?", Bronvraag.paginaBericht("Wat staat er?", " ")) // alleen een afbeelding
    }
}
