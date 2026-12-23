package nl.documind.app.study

import org.junit.Assert.assertEquals
import org.junit.Test

class QuizletTest {
    private fun paren(tekst: String) = Quizlet.lees(tekst).map { it.vraag to it.antwoord }

    @Test
    fun heenEnTerugGeeftDezelfdeKaartjes() {
        val stapel = listOf(Kaartjes.eigen("Wat is\neen tab?", "Een\tteken"), Kaartjes.eigen("Wie?", "De raad; of het college"))
        assertEquals("Wat is een tab?\tEen teken\nWie?\tDe raad; of het college", Quizlet.schrijf(stapel))
        assertEquals(listOf("Wat is een tab?" to "Een teken", "Wie?" to "De raad; of het college"), paren(Quizlet.schrijf(stapel)))
    }

    @Test
    fun antwoordVanMeerRegelsBlijftBijElkaar() =
        assertEquals(listOf("A" to "een\ntwee", "B" to "drie"), paren("A\teen\r\ntwee\r\n\r\nB\tdrie\r\n"))

    @Test
    fun andereTekstEnHalveKaartjesGevenNiets() = assertEquals(emptyList<Any>(), paren("Zomaar een zin.\nzonder\t\n\tvraag"))
}
