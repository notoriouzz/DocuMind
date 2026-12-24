package nl.documind.app.ai

import nl.documind.app.data.ChatRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GesprekregelsTest {
    init { java.util.Locale.setDefault(java.util.Locale.forLanguageTag("nl-NL")) } // namen in de taal van de knoppen

    @Test
    fun inkortenHoudtLaatsteBerichtenEnBegintMetVraag() {
        val berichten = listOf(
            ChatBericht(true, "a".repeat(100)), ChatBericht(false, "b".repeat(100)),
            ChatBericht(true, "c".repeat(100)), ChatBericht(false, "d".repeat(100)),
        )
        assertEquals(berichten, Gesprekregels.inkorten(berichten, 1000))
        // Ruimte voor 3 berichten: het oudste antwoord valt eraf zodat het met een vraag begint
        val kort = Gesprekregels.inkorten(berichten, 300)
        assertEquals(listOf("c", "d"), kort.map { it.tekst.first().toString() })
        assertTrue(Gesprekregels.inkorten(berichten, 50).isEmpty())
    }

    @Test
    fun opmaakVetOpsommingEnKop() {
        val t = Gesprekregels.opmaak("## Kop\n* **Vet** woord en *schuin*\n- tweede\n5 * 3 = 15")
        assertEquals("Kop\n• Vet woord en schuin\n• tweede\n5 * 3 = 15", t.text)
        assertTrue(t.spanStyles.isNotEmpty())
    }

    @Test
    fun formulesWordenLeesbaar() {
        fun t(s: String) = Gesprekregels.opmaak(s).text
        assertEquals("Like dx and dx × dx.", t("Like \$dx\$ and \$dx \\times dx\$."))
        assertEquals("dy/dx = 2x en x²", t("\$\$\\frac{dy}{dx} = 2x\$\$ en \$x^2\$"))
        assertEquals("Het kost $5 of $10, soms $5/$10.", t("Het kost \$5 of \$10, soms \$5/\$10."))
        assertEquals("dx × dx.", Gesprekregels.voorTeLezen("\$dx \\times dx\$"))
    }

    @Test
    fun titelVanEersteVraag() {
        assertEquals("Wat is een omgevingsvergunning?", ChatRepository.titelVan("  Wat is een omgevingsvergunning?\nNog meer"))
        val lang = ChatRepository.titelVan("Kun je mij uitleggen hoe de procedure voor een omgevingsvergunning precies werkt in Nederland")
        assertTrue(lang.endsWith("…"))
        assertTrue(lang.length <= 51)
        assertEquals("Gesprek", ChatRepository.titelVan("   "))
    }

    @Test
    fun voorlezenZonderOpmaakEnBronnummers() {
        assertEquals(
            "Antwoord.\nDe termijn is acht weken.\nBinnen een jaar:\n\"Het college beslist\".",
            Gesprekregels.voorTeLezen("## Antwoord\n\n* De termijn is **acht weken** [1].\n- Binnen een jaar:\n\"Het college beslist\" [2, 3]"),
        )
    }
}
