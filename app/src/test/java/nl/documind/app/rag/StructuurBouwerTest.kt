package nl.documind.app.rag

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StructuurBouwerTest {
    @Test
    fun bekendeKoppenUitWord() {
        val bekend = listOf(Kop(3, "Inleiding", 0), Kop(4, "Wat een lange kop is en hoe hij doorloopt", 0), Kop(3, "Slot", 1))
        val b = StructuurBouwer(bekend)
        b.voegPaginaToe(0, "Titelblad\nInleiding\nHoofdstuk 9 Dit is gewone tekst\nWat een lange kop is en\nhoe hij doorloopt\nMeer tekst.")
        b.voegPaginaToe(1, "Laatste zin.\nSlot\nEinde.")
        assertEquals(bekend, b.resultaat().first)
    }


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
    fun herkentBijlagenEnToelichting() {
        assertEquals(1 to "Nota van toelichting", KopHerkenner.herken("NOTA VAN TOELICHTING "))
        assertEquals(1 to "Memorie van toelichting", KopHerkenner.herken("Memorie van toelichting"))
        assertEquals(2 to "Bijlage I bij artikel 1.1 van dit besluit (begrippen)", KopHerkenner.herken("BIJLAGE I BIJ ARTIKEL 1.1 VAN DIT BESLUIT (BEGRIPPEN)"))
        assertEquals(2 to "Bijlage 2 Overzicht", KopHerkenner.herken("Bijlage 2 Overzicht"))
        assertNull(KopHerkenner.herken("BIJLAGE I Artikel 16.27 Ow, afdeling 3.4")) // tabelcel
        assertNull(KopHerkenner.herken("Bijlage I bij het Besluit bouwwerken leefomgeving"))
        assertNull(KopHerkenner.herken("De nota van toelichting"))
        assertNull(KopHerkenner.herken("Bijlage V Artikel 16.40 Ow en afdeling"))
        assertNull(KopHerkenner.herken("Bijlage II Behoeft geen omzetting Arbitrage."))
    }

    /** Omgevingsbesluit (12-2026): de toelichting hing onder "Artikel 15.2 (citeertitel)". */
    @Test
    fun toelichtingSluitHetLaatsteHoofdstukAf() {
        val tekst = (1..200).joinToString(" ") { "woord$it" } + "."
        val b = StructuurBouwer()
        b.voegPaginaToe(0, "HOOFDSTUK 15 SLOTBEPALINGEN\nArtikel 15.2 (citeertitel)\n$tekst")
        b.voegPaginaToe(1, "BIJLAGE I BIJ ARTIKEL 1.1 (BEGRIPPEN)\n$tekst")
        b.voegPaginaToe(2, "NOTA VAN TOELICHTING\nInhoudsopgave\n$tekst\nHoofdstuk 1 Algemene bepalingen\n$tekst")
        assertEquals(
            listOf("Hoofdstuk 15 Slotbepalingen › Artikel 15.2 (citeertitel)", "Bijlage I bij artikel 1.1 (begrippen)", "Nota van toelichting", "Nota van toelichting › Hoofdstuk 1 Algemene bepalingen"),
            b.resultaat().second.map { it.context }
        )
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

    @Test
    fun streepjeNaHetNummerEnInhoudsopgaveMetPuntjes() {
        assertEquals(3 to "Hoofdstuk 1 – Les 1: Inleiding en begrippen", KopHerkenner.herken("Hoofdstuk 1 – Les 1: Inleiding en begrippen"))
        assertEquals(2 to "Bijlage – Overzicht van uitspraken", KopHerkenner.herken("Bijlage – Overzicht van uitspraken"))
        assertNull(KopHerkenner.herken("Hoofdstuk 1 – Les 1: Inleiding en begrippen...........................5"))
        assertNull(KopHerkenner.herken("Hoofdstuk 1 – zoals gezegd – gaat over begrippen"))
        val b = StructuurBouwer()
        b.voegPaginaToe(0, "Hoofdstuk 3 – Les 3: Onroerende zaken en\noverdrachtsbelasting\nDit is tekst.")
        assertEquals("Hoofdstuk 3 – Les 3: Onroerende zaken en overdrachtsbelasting", b.resultaat().first.single().titel)
    }

    @Test
    fun herkentEngelseKoppen() {
        assertEquals(3 to "Chapter 2 Rights of tenants", KopHerkenner.herken("Chapter 2 Rights of tenants"))
        assertEquals(3 to "Chapter 2 Rights of tenants", KopHerkenner.herken("CHAPTER 2 RIGHTS OF TENANTS"))
        assertEquals(2 to "Appendix B: Forms", KopHerkenner.herken("Appendix B: Forms"))
        assertEquals(6 to "Section 4.1", KopHerkenner.herken("Section 4.1"))
        assertNull(KopHerkenner.herken("Section 4 The council shall decide within eight weeks."))
        assertNull(KopHerkenner.herken("Part of the agreement"))
    }

    @Test
    fun koppenMetEenPuntErachter() { // zoals in oude Engelse boeken
        val b = StructuurBouwer()
        b.voegPaginaToe(0, "CHAPTER I.\nTO DELIVER YOU FROM THE PRELIMINARY\nTERRORS.\nThe preliminary terror can be abolished once for all.")
        b.voegPaginaToe(1, "CHAPTER II.\nON CIVIL LAW.\nWe shall find that this is text.")
        assertEquals(listOf("Chapter I. To deliver you from the preliminary terrors", "Chapter II. On civil law"), b.resultaat().first.map { it.titel })
    }
}
