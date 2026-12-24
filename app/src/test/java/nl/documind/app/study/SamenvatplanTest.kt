package nl.documind.app.study

import nl.documind.app.data.db.StukEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SamenvatplanTest {
    init { java.util.Locale.setDefault(java.util.Locale.forLanguageTag("nl-NL")) } // namen in de taal van de knoppen


    private fun stuk(nr: Int, context: String, tekens: Int = 3000) =
        StukEntity(documentId = 1, volgorde = nr, paginaVan = nr, paginaTot = nr, context = context, tekst = "x".repeat(tekens))

    private fun hoofdstukken(vararg titels: String) = titels.map { Hoofdstuk(it, listOf(Deel(0, 0, ""))) }

    @Test
    fun perHoofdstukEnInDelenDiePassen() {
        val plan = Samenvatplan.hoofdstukken((0..4).map { stuk(it, "Hoofdstuk 1 › Artikel $it") } + stuk(5, "Hoofdstuk 2"))
        assertEquals(listOf("Hoofdstuk 1", "Hoofdstuk 2"), plan.map { it.titel })
        assertEquals(listOf(3, 1), plan.map { it.delen.size }) // 2 stukken van 3000 tekens per deel
        assertTrue(plan.flatMap { it.delen }.all { it.tekst.length <= Samenvatplan.MAX_TEKENS })
        assertEquals(0 to 4, plan[0].paginaVan to plan[0].paginaTot)
        assertEquals(3 + 1 + 1 + 1, Samenvatplan.stappen(plan)) // delen, hoofdstuk 1, hoofdstuk 2, geheel
        assertEquals(1, Samenvatplan.stappen(plan.drop(1)))
    }

    @Test
    fun eenBoekGaatEenKopDieper() {
        val plan = Samenvatplan.hoofdstukken(listOf(stuk(0, "Boek 1 › Titel 1"), stuk(1, "Boek 1 › Titel 2")))
        assertEquals(listOf("Titel 1", "Titel 2"), plan.map { it.titel })
    }

    @Test
    fun geenOnderscheidInHoofdstukkenIsLeeg() {
        assertTrue(Samenvatplan.hoofdstukken(emptyList()).isEmpty())
        assertTrue(Samenvatplan.hoofdstukken((0..9).map { stuk(it, "") }).isEmpty())
        assertTrue(Samenvatplan.hoofdstukken((0..49).map { stuk(it, "Artikel $it") }).isEmpty()) // te veel om uit te kiezen
    }

    @Test
    fun groteToelichtingWordtPerHoofdstukVerdeeld() {
        val toelichting = (1..60).map { stuk(it, if (it < 30) "Nota van toelichting" else "Nota van toelichting › Hoofdstuk ${it / 30} › Artikel $it") }
        val plan = Samenvatplan.hoofdstukken(listOf(stuk(0, "Hoofdstuk 1")) + toelichting)
        assertEquals(listOf("Hoofdstuk 1", "Nota van toelichting", "Nota van toelichting › Hoofdstuk 1", "Nota van toelichting › Hoofdstuk 2"), plan.map { it.titel })
    }

    @Test
    fun staartjeHoortBijHetVorigeHoofdstuk() {
        val plan = Samenvatplan.hoofdstukken(listOf(
            stuk(0, "Hoofdstuk 1 Begin").copy(tekst = "Hoofdstuk 1 Begin. Eerste zin."),
            stuk(1, "Hoofdstuk 2 Vervolg").copy(tekst = "Laatste zin van een. HOOFDSTUK 2 VERVOLG Nieuwe zin."),
        ))
        assertTrue(plan[0].delen.last().tekst.endsWith("Laatste zin van een."))
        assertEquals("[Hoofdstuk 2 Vervolg]\nHOOFDSTUK 2 VERVOLG Nieuwe zin.", plan[1].delen[0].tekst)
    }

    @Test
    fun logischeNamen() {
        val h = hoofdstukken("", "Hoofdstuk 4 Bevoegd gezag…", "Hoofdstuk 5 Project", "Hoofdstuk 8 Geld", "Hoofdstuk 10 Procedures", "Hoofdstuk 11 Milieu", "Bijlage I Begrippen", "Nota › Hoofdstuk 4", "Nota › Hoofdstuk 5")
        fun naam(vararg nr: Int) = Samenvatplan.naam(Keuze.Hoofdstukken(nr.toList()), h)
        assertEquals("Hoofdstuk 4 Bevoegd gezag", naam(1))
        assertEquals("Begin", naam(0))
        assertEquals("Hoofdstuk 4 en 5", naam(1, 2))
        assertEquals("Hoofdstuk 4, 8 en 11", naam(1, 3, 5))
        assertEquals("Hoofdstuk 4–11", naam(1, 2, 3, 4, 5))
        assertEquals("Hoofdstuk 4 en 5 (Nota)", naam(7, 8))
        assertEquals("Hoofdstuk 4 (Nota)", naam(7))
        assertEquals("Hoofdstuk 11 Milieu en 1 meer", naam(5, 6))
        assertEquals("Hele document", naam(*h.indices.toList().toIntArray()))
        assertEquals("Pagina 3–10", Samenvatplan.naam(Keuze.Paginas(2, 9), h))
        assertEquals("Pagina 3", Samenvatplan.naam(Keuze.Paginas(2, 2), h))
    }

    @Test
    fun keuzeHeenEnTerug() {
        for (k in listOf(Keuze.Hoofdstukken(listOf(0, 4, 12)), Keuze.Paginas(0, 41))) assertEquals(k, Keuze.lees(k.alsTekst()))
    }

    @Test
    fun kaptNaHetMaximumAantalPunten() {
        assertEquals("Inleiding.\n- een\n- twee", Samenvatplan.kap("Inleiding.\n- een\n- twee\n- drie\n- vi", 2))
        assertEquals("- een\nvervolg", Samenvatplan.kap(" - een\nvervolg\n", 2))
        assertEquals("Geen punten.", Samenvatplan.kap("Geen punten.", 2))
    }

    @Test
    fun geenEnkelStukGaatVerloren() {
        val stukken = (0..60).map { stuk(it, "Hoofdstuk ${it / 7}", tekens = 500 + it * 60) }
        val delen = Samenvatplan.hoofdstukken(stukken).flatMap { it.delen }
        assertEquals(stukken.sumOf { it.tekst.length }, delen.sumOf { d -> d.tekst.count { it == 'x' } })
    }
}
