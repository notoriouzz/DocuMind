package nl.documind.app.ui.viewer

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VoorleestekstTest {
    private fun tekst(vararg paginas: String) = Voorleestekst(paginas.size) { paginas[it] }
    private fun alles(t: Voorleestekst, vanaf: Int = 0): List<Voorleeszin> = runBlocking {
        generateSequence(t.start(vanaf)) { z -> runBlocking { t.volgende(z) } }.toList()
    }

    /** Zoals het Omgevingsbesluit: voetregel met oplopend nummer, en zinnen die over de pagina heen lopen. */
    private val wet = arrayOf(
        "Artikel 1\nDit is een hele zin die op deze pagina staat en eindigt. De zienswijzen zijn betrok-\nStaatsblad 2018 290 38",
        "ken bij het vaststellen van het project; en\nc. de maatregelen waartoe de bevoegde autoriteit heeft besloten.\nStaatsblad 2018 290 39",
        "HOOFDSTUK 2 ADVIES\nHier begint een nieuw hoofdstuk met een gewone zin.\nStaatsblad 2018 290 40",
    )

    @Test
    fun voetregelWegEnZinnenHeel() {
        val zinnen = alles(tekst(*wet))
        assertEquals(
            listOf(
                "Artikel 1 Dit is een hele zin die op deze pagina staat en eindigt.",
                "De zienswijzen zijn betrokken bij het vaststellen van het project;",
                "en c. de maatregelen waartoe de bevoegde autoriteit heeft besloten.",
                "HOOFDSTUK 2 ADVIES Hier begint een nieuw hoofdstuk met een gewone zin.",
            ),
            zinnen.map { it.tekst },
        )
        // Tweede zin: vier woorden op de eerste pagina ("betrok-" telt mee), de rest op de volgende
        assertEquals(listOf(-1, 4, -1, -1), zinnen.map { it.vervolg })
        assertEquals(listOf(0, 0, 1, 2), zinnen.map { it.pagina })
    }

    @Test
    fun begintBovenaanAlsJeMiddenInEenZinStart() =
        assertEquals("ken bij het vaststellen van het project;", alles(tekst(*wet), 1).first().tekst)

    @Test
    fun zinseindeNietDubbelNaEenEerdereStartOpDiePagina() = runBlocking {
        val t = tekst(*wet)
        t.start(1)
        t.start(2)
        assertEquals("en c. de maatregelen waartoe de bevoegde autoriteit heeft besloten.", t.volgende(t.bij(0, 14)!!)!!.tekst)
    }

    @Test
    fun koppenEnGewoneTekstBlijvenStaan() {
        // Artikelnummers lopen ook op, maar dat zijn koppen
        assertEquals(3, alles(tekst(*Array(3) { "Artikel ${it + 1}\nDe tekst van dit artikel is lang genoeg voor een zin." })).count { "Artikel" in it.tekst })
        // Alleen regels die overal hetzelfde zijn: dan is dat de tekst
        assertEquals(3, alles(tekst(*Array(3) { "Testdocument\nPagina ${it + 1} van 3" })).size)
        // Twee pagina's met toevallig dezelfde regel is geen koptekst
        assertEquals("Inleiding Eerste stuk tekst van het document hier.", alles(tekst("Inleiding\nEerste stuk tekst van het document hier.", "Inleiding\nTweede stuk tekst van het document.")).first().tekst)
    }

    @Test
    fun opsommingEnTitelZijnGeenVervolg() {
        assertEquals(0, Voorleestekst.vervolg("dit zijn de onderdelen van de lange opsomming", "a. het eerste onderdeel."))
        assertEquals(0, Voorleestekst.vervolg("Jaarverslag", "In dit verslag staat veel."))
        assertEquals(0, Voorleestekst.vervolg("Klaar.", "en verder."))
        assertEquals("Staten beslissen.".length, Voorleestekst.vervolg("hierover nemen in alle gevallen Gedeputeerde", "Staten beslissen. Daarna"))
    }

    @Test
    fun vooruitTerugEnBijEenWoord() = runBlocking {
        val t = tekst(*wet)
        val eerste = t.start(0)!!
        val tweede = t.volgende(eerste)!!
        val derde = t.volgende(tweede)!!
        assertEquals(tweede, t.vorige(derde))
        assertEquals(eerste, t.vorige(tweede))
        assertNull(t.vorige(eerste))
        assertEquals(tweede, t.bij(0, 14))
        assertEquals(derde, t.bij(1, 10))
        // Getikt op het einde van de zin van de vorige pagina
        assertEquals("ken bij het vaststellen van het project;", t.bij(1, 2)!!.tekst)
    }
}
