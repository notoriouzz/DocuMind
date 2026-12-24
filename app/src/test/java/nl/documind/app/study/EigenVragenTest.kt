package nl.documind.app.study

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EigenVragenTest {
    private fun lees(vararg paginas: String) = Kaartjes.uitDocument(paginas.mapIndexed { i, t -> i to t }).map { Triple(it.vraag, it.antwoord, it.paginaNr) }

    @Test
    fun neemtVraagEnAntwoordOver() {
        val uit = lees(
            """
            Check jezelf
            1. Een vereniging leent gratis boeken uit aan haar leden en krijgt daarvoor een bijdrage van de ge-
            meente. Moet zij een administratie bijhouden?
            Antwoord: Ja. Dat moet altijd (art. 7 lid 1).
            2. Hoelang bewaar je die?
            Antwoord: Zeven jaar. Daarna mag de administratie weg, behalve als er nog een onderzoek loopt naar de
            jaren daarvoor.
            1.2 Leerdoel 2 – Het volgende onderwerp
            Uitleg
            """.trimIndent()
        )
        assertEquals(
            listOf(
                Triple("Een vereniging leent gratis boeken uit aan haar leden en krijgt daarvoor een bijdrage van de gemeente. Moet zij een administratie bijhouden?", "Ja. Dat moet altijd (art. 7 lid 1).", 0),
                Triple("Hoelang bewaar je die?", "Zeven jaar. Daarna mag de administratie weg, behalve als er nog een onderzoek loopt naar de jaren daarvoor.", 0),
            ), uit
        )
    }

    @Test
    fun overEenPaginagrensEnStoptBijEenKopje() {
        val uit = lees("1. Waarom is dat zo?\nAntwoord: Omdat de regel dan ook geldt voor wie later", "Pagina 2 van 9\naansluit.\nKern van les 6\nDe les gaat over regels en over de vraag wanneer je die toepast.")
        assertEquals(listOf(Triple("Waarom is dat zo?", "Omdat de regel dan ook geldt voor wie later aansluit.", 0)), uit)
    }

    @Test
    fun zonderVraagGeenKaartje() = assertTrue(lees("Gewone tekst.\nAntwoord: op een brief van gisteren.").isEmpty())

    @Test
    fun engelseVragen() {
        val k = Kaartjes.uitDocument(listOf(0 to "Page 1 of 9\n1. What is a tenant?\nAnswer: A person who rents a home.\n2. Who owns it?\nAnswer: The landlord."))
        assertEquals(listOf("What is a tenant?" to "A person who rents a home.", "Who owns it?" to "The landlord."), k.map { it.vraag to it.antwoord })
    }
}
