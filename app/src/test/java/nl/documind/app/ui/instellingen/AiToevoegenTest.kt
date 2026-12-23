package nl.documind.app.ui.instellingen

import org.junit.Assert.assertEquals
import org.junit.Test

class AiToevoegenTest {
    @Test
    fun `gedownload bestand wordt aan de grootte herkend`() {
        assertEquals(Soort.AI, soortVan(2_588_147_712)) // de versie tot en met DocuMind 1.2.0
        assertEquals(Soort.AI, soortVan(2_481_831_936)) // de versie van 14-12-2026, sinds 1.2.1
        assertEquals(Soort.ZOEKMODEL, soortVan(ZOEK_BYTES))
        assertEquals(Soort.ONBEKEND, soortVan(ZOEK_BYTES - 1)) // half gedownload
        assertEquals(Soort.ONBEKEND, soortVan(900_000_000))
        assertEquals(Soort.ONBEKEND, soortVan(0))
    }
}
