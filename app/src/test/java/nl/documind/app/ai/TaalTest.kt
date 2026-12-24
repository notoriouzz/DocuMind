package nl.documind.app.ai

import nl.documind.app.rag.Bronvraag
import nl.documind.app.study.Samenvatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TaalTest {
    private fun allemaal(taal: String, vararg zinnen: String) = zinnen.forEach { assertEquals(it, taal, Taal.herken(it)) }

    @Test
    fun korteVragen() {
        allemaal("nl", "Wat is de deadline?", "Hoeveel moet ik betalen?", "Vat samen", "Leg uit in makkelijke taal", "Wanneer gaat dit in?", "Wie heeft deze brief gestuurd?")
        allemaal("en", "What is the deadline?", "How much do I have to pay?", "Summarize this", "Explain it in simple words", "Who sent this letter?")
        allemaal("de", "Was muss ich tun?", "Wie viel muss ich bezahlen?", "Fasse das zusammen", "Wer hat den Brief geschickt?")
        allemaal("fr", "Que dois-je faire ?", "Combien dois-je payer ?", "Quelle est la date limite ?")
        allemaal("es", "¿Qué tengo que hacer?", "¿Cuánto debo pagar?")
        allemaal("it", "Che cosa devo fare?", "Quanto devo pagare?")
        allemaal("pt", "O que eu devo fazer?", "Quando devo pagar? Não sei")
        allemaal("tr", "Ne kadar ödemem gerekiyor?", "Bu mektup ne için?")
        allemaal("pl", "Co muszę zrobić?", "Ile muszę zapłacić?")
        allemaal("ar", "ماذا يجب أن أفعل؟"); allemaal("uk", "Що мені потрібно зробити і коли її"); allemaal("ru", "Что я должен сделать, чтобы вы ответили?")
        allemaal("zh", "我需要做什么？"); allemaal("ja", "何をすればいいですか")
    }

    @Test
    fun teWeinigOmTeZeggen() = listOf("", "ok", "p. 5?", "12-03-2027", "IBAN?").forEach { assertNull(it, Taal.herken(it)) }

    @Test
    fun langeTekstInEenOnbekendeTaal() {
        assertNull(Taal.herken("Hyvä asiakas, olemme vastaanottaneet hakemuksenne ja käsittelemme sen mahdollisimman pian. Mikäli tarvitsemme lisätietoja, otamme teihin yhteyttä kirjallisesti. Käsittelyaika on yleensä noin neljä viikkoa hakemuksen saapumisesta. Ystävällisin terveisin kaupungin asiakaspalvelu"))
        assertEquals("nl", Taal.herken("Geachte heer Jansen, hierbij ontvangt u de factuur voor het onderhoud van uw cv-ketel. Wij verzoeken u het bedrag binnen veertien dagen over te maken. Heeft u vragen, neem dan contact op met onze klantenservice."))
    }

    @Test
    fun uitdrukkelijkVerzoekGaatVoor() {
        assertEquals("en", Taal.gevraagd("Geef het antwoord in het Engels"))
        assertEquals("en", Taal.gevraagd("Vertaal dit van het Duits naar het Engels"))
        assertEquals("ar", Taal.gevraagd("Vertaal de samenvatting naar het Arabisch"))
        assertEquals("es", Taal.gevraagd("Translate this letter to Spanish"))
        assertEquals("nl", Taal.gevraagd("Explain it in simple Dutch"))
        assertEquals("fr", Taal.gevraagd("Geef een Franse vertaling"))
        assertEquals("nl", Taal.gevraagd("Bitte auf Niederländisch"))
        assertEquals("en", Taal.gevraagd("İngilizce cevap ver"))
        assertNull(Taal.gevraagd("Is deze brief in het Engels?"))
        assertNull(Taal.gevraagd("Tell me about the Dutch government"))
        assertNull(Taal.gevraagd("Wat zegt de Nederlandse wet hierover?"))
    }

    @Test
    fun taalWisseltMeeMetHetGesprek() {
        val nl = "Wat staat er in deze brief?"
        assertEquals("en", Taal.vanAntwoord("What do I have to do?", listOf(nl)))
        assertEquals("nl", Taal.vanAntwoord("Wat moet ik doen?", listOf("What is this?", "Translate it to German")))
        assertEquals("en", Taal.vanAntwoord("ok?", listOf(nl, "What is this?"))) // te kort: zoals de vorige vraag
        assertEquals("en", Taal.vanAntwoord(nl, listOf("Antwoord voortaan in het Engels")))
        assertEquals("nl", Taal.vanAntwoord("Graag weer in het Nederlands", listOf("Antwoord voortaan in het Engels")))
        assertNull(Taal.vanAntwoord("ok?"))
    }

    @Test
    fun opdrachtNoemtDeTaal() {
        assertTrue(Gesprekregels.systeem("nl").contains("in het Nederlands"))
        assertTrue(Gesprekregels.systeem("de").endsWith("in German."))
        assertTrue(Bronvraag.systeem(null).endsWith("same language as the user's question."))
        assertTrue(Samenvatter.opdrachten("fr").deel.contains("in French"))
        assertTrue(Bronvraag.bericht("Why?", emptyList(), "en", "- point").let { "Summary of the document:\n- point" in it && it.endsWith("(Write your answer in English.)") })
    }
}
