package nl.documind.app.study

import nl.documind.app.data.db.StukEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SamenvatplanTest {

    private fun stuk(nr: Int, context: String, tekens: Int = 3000) =
        StukEntity(documentId = 1, volgorde = nr, paginaVan = nr, paginaTot = nr, context = context, tekst = "x".repeat(tekens))

    @Test
    fun leegDocument() = assertEquals(emptyList<Hoofdstuk>(), Samenvatplan.maak(emptyList()))

    @Test
    fun perHoofdstukEnInDelenDiePassen() {
        val plan = Samenvatplan.maak((0..9).map { stuk(it, "Hoofdstuk 1 › Artikel $it") } + stuk(10, "Hoofdstuk 2"))
        assertEquals(listOf("Hoofdstuk 1", "Hoofdstuk 2"), plan.map { it.titel })
        assertEquals(listOf(3, 1), plan.map { it.delen.size }) // 4 stukken van 3000 tekens per deel
        assertTrue(plan.flatMap { it.delen }.all { it.tekst.length <= Samenvatplan.MAX_TEKENS })
        assertEquals(0 to 9, plan[0].paginaVan to plan[0].paginaTot)
        assertEquals(3 + 1 + 1 + 1, Samenvatplan.stappen(plan)) // delen, hoofdstuk 1, hoofdstuk 2, document
    }

    @Test
    fun eenBoekGaatEenKopDieper() {
        val plan = Samenvatplan.maak(listOf(stuk(0, "Boek 1 › Titel 1"), stuk(1, "Boek 1 › Titel 2")))
        assertEquals(listOf("Titel 1", "Titel 2"), plan.map { it.titel })
    }

    @Test
    fun groteToelichtingWordtPerHoofdstukVerdeeld() {
        val toelichting = (1..60).map { stuk(it, if (it < 30) "Nota van toelichting" else "Nota van toelichting › Hoofdstuk ${it / 30} › Artikel $it") }
        val plan = Samenvatplan.maak(listOf(stuk(0, "Hoofdstuk 1")) + toelichting)
        assertEquals(listOf("Hoofdstuk 1", "Nota van toelichting", "Nota van toelichting › Hoofdstuk 1", "Nota van toelichting › Hoofdstuk 2"), plan.map { it.titel })
    }

    @Test
    fun zonderKoppenOfMetTeVeelKoppenPerBlok() {
        assertEquals(listOf("", "", ""), Samenvatplan.maak((0..9).map { stuk(it, "") }).map { it.titel })
        assertEquals(13, Samenvatplan.maak((0..49).map { stuk(it, "Artikel $it") }).size)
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
        val delen = Samenvatplan.maak(stukken).flatMap { it.delen }
        assertEquals(stukken.sumOf { it.tekst.length }, delen.sumOf { d -> d.tekst.count { it == 'x' } })
    }
}
