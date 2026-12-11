package nl.documind.app.rag

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StructuurBouwerTest {

    @Test
    fun herkentKoppenUitWetteksten() {
        assertEquals(5 to "Afdeling 10.3 Omgevingsvisies", KopHerkenner.herken("AFDELING 10.3 OMGEVINGSVISIES "))
        assertEquals(6 to "§ 10.4.1 Algemeen", KopHerkenner.herken("§ 10.4.1 Algemeen"))
        assertEquals(7, KopHerkenner.herken("Artikel 10.7 (motiveringsplicht vroegtijdige publieksparticipatie")?.first)
        assertEquals(7, KopHerkenner.herken("Artikel 10.7a (publicatie ontwerp)")?.first)
        assertEquals(4 to "Titel 1. Algemene bepalingen", KopHerkenner.herken("Titel 1. Algemene bepalingen"))
        assertEquals(3 to "Hoofdstuk 2", KopHerkenner.herken("HOOFDSTUK 2"))
        assertEquals(7 to "Artikel I", KopHerkenner.herken("ARTIKEL I"))
        assertEquals(3 to "Hoofdstuk 1 Algemene bepalingen", KopHerkenner.herken("Hoofdstuk 1 Algemene bepalingen"))
        assertEquals(7 to "Artikel 1.1 (begripsbepalingen)", KopHerkenner.herken("Artikel 1.1 (begripsbepalingen)"))
        assertEquals(3 to "Hoofdstuk 8 Financiële bepalingen", KopHerkenner.herken("Hoofdstuk 8 Financiële bepalingen"))
        assertEquals(5 to "Afdeling 3.1 Aanwijzing van rijkswateren", KopHerkenner.herken("AFDELING 3.1 AANWIJZING VAN RIJKSWATEREN"))
        assertEquals(6 to "§ 4.1.1 Algemeen", KopHerkenner.herken("§ 4.1.1 Algemeen"))
    }

    @Test
    fun negeertLopendeTekstEnWijzigingsopdrachten() {
        assertNull(KopHerkenner.herken("Artikel 10.7 wordt als volgt gewijzigd:"))
        assertNull(KopHerkenner.herken("artikel 16.56, eerste lid, van de Omgevingswet, de"))
        assertNull(KopHerkenner.herken("Artikel 2.15, tweede lid, Bal stond daar onbedoeld aan in de weg."))
        assertNull(KopHerkenner.herken("Afdelingen van de gemeente zijn verantwoordelijk."))
        assertNull(KopHerkenner.herken("Staatsblad 2020 400 1252"))
        // Zinnen uit een toelichting die met "Hoofdstuk N" beginnen (Omgevingsbesluit, 12-2026)
        assertNull(KopHerkenner.herken("Hoofdstuk 2 van deze toelichting beschrijft de belangrijkste beleidsma"))
        assertNull(KopHerkenner.herken("Hoofdstuk 10 (afdeling 10.6) van dit besluit bevat regels over de"))
        assertNull(KopHerkenner.herken("Hoofdstuk 7 en hoofdstuk 11 van het Besluit activiteiten leefomgeving"))
        assertNull(KopHerkenner.herken("Hoofdstuk 19 blijft achter in de Wm (en"))
        assertNull(KopHerkenner.herken("Afdeling 3.2 regelt de begrenzing van beperkingengebieden"))
    }

    @Test
    fun kaleKopKrijgtNaamVanVolgendeRegel() {
        val b = StructuurBouwer()
        b.voegPaginaToe(0, "HOOFDSTUK 1\nALGEMENE BEPALINGEN\nArtikel 1.1 (begripsbepalingen)\nDe begrippen in de bijlage.")
        val (koppen, _) = b.resultaat()
        assertEquals(listOf("Hoofdstuk 1 Algemene bepalingen", "Artikel 1.1 (begripsbepalingen)"), koppen.map { it.titel })
        assertEquals(listOf(3, 7), koppen.map { it.niveau })
    }

    @Test
    fun afgebrokenKopInHoofdlettersWordtSamengevoegd() {
        val b = StructuurBouwer()
        b.voegPaginaToe(0, "AFDELING 3.2 AANWIJZING EN BEGRENZING VAN BEPERKINGENGE-\nBIEDEN\nArtikel 3.4 (aanwijzing)\nTekst van het artikel.")
        val titels = b.resultaat().first.map { it.titel }
        assertEquals("Afdeling 3.2 Aanwijzing en begrenzing van beperkingengebieden", titels.first())
    }

    @Test
    fun artikelkopMetHaakjeOverTweeRegels() {
        val b = StructuurBouwer()
        b.voegPaginaToe(0, "Artikel 1.3 (aanwijzing verboden activiteiten met aanzienlijk\nnadelige gevolgen)\n[Gereserveerd]\n" +
            "Artikel 10.1 (overleg bestuursorgaan voorafgaand aan voorberei-\ndingsbesluit)\nHet bevoegde bestuursorgaan voert overleg.")
        assertEquals(
            listOf(
                "Artikel 1.3 (aanwijzing verboden activiteiten met aanzienlijk nadelige gevolgen)",
                "Artikel 10.1 (overleg bestuursorgaan voorafgaand aan voorbereidingsbesluit)",
            ),
            b.resultaat().first.map { it.titel }
        )
    }

    @Test
    fun inhoudsopgavePaginaWordtOvergeslagen() {
        val b = StructuurBouwer()
        val inhoud = (1..10).joinToString("\n") { "HOOFDSTUK $it ONDERWERP $it" }
        b.voegPaginaToe(1, "INHOUDSOPGAVE\n$inhoud")
        b.voegPaginaToe(2, "HOOFDSTUK 1 ONDERWERP 1\n" + "Echte tekst van het hoofdstuk. ".repeat(10))
        val koppen = b.resultaat().first
        assertEquals(1, koppen.size)
        assertEquals(2, koppen.single().paginaNr)
    }

    @Test
    fun stukkenHebbenPaginasEnContext() {
        val b = StructuurBouwer()
        val zin = "Dit is een zin van tien woorden voor de test. "
        b.voegPaginaToe(0, "Hoofdstuk 10 Participatie\nAfdeling 10.3 Omgevingsvisies\n" + zin.repeat(30))
        b.voegPaginaToe(1, zin.repeat(30))
        b.voegPaginaToe(2, "Afdeling 10.4 Programma's\n" + zin.repeat(20))
        val (koppen, stukken) = b.resultaat()

        assertEquals(3, koppen.size)
        assertEquals(2, koppen.last().paginaNr)
        // Alle woorden komen precies één keer terug
        val totaal = stukken.sumOf { it.tekst.split(' ').size }
        assertEquals(3 + 3 + 300 + 300 + 3 + 200, totaal)
        // Elk stuk is hoogstens 550 woorden en eindigt (op het laatste na) op een zinseinde
        assertTrue(stukken.all { it.tekst.split(' ').size <= StructuurBouwer.MAX_WOORDEN })
        assertTrue(stukken.dropLast(1).all { it.tekst.endsWith(".") })
        // Context van het eerste stuk
        assertEquals("Hoofdstuk 10 Participatie › Afdeling 10.3 Omgevingsvisies", stukken.first().context)
        assertEquals(0, stukken.first().paginaVan)
        // Het stuk na de nieuwe afdeling begint bij die afdeling
        val laatste = stukken.last()
        assertTrue(laatste.context.endsWith("Afdeling 10.4 Programma's"))
        assertEquals(2, laatste.paginaTot)
    }

    @Test
    fun herhaaldeKopBovenaanPaginaTeltEenKeer() {
        val b = StructuurBouwer()
        b.voegPaginaToe(0, "Hoofdstuk 3 Regels\ntekst")
        b.voegPaginaToe(1, "Hoofdstuk 3 Regels\nmeer tekst")
        assertEquals(1, b.resultaat().first.size)
    }
}
