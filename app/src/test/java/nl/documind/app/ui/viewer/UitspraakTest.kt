package nl.documind.app.ui.viewer

import org.junit.Assert.assertEquals
import org.junit.Test

class UitspraakTest {
    private fun zeg(tekst: String, eigen: Map<String, String> = emptyMap()) = Uitspraak.van(tekst.split(' '), eigen).joinToString(" ")

    @Test
    fun afkortingenVoluit() {
        assertEquals("Zie artikel 5 juncto artikel 7, lid 2 (Staatsblad 2018, nummer 290).", zeg("Zie art. 5 jo. art. 7, lid 2 (Stb. 2018, nr. 290)."))
        assertEquals("dat geldt tot en met 20 vierkante meter, met betrekking tot water.", zeg("dat geldt t/m 20 m2, m.b.t. water."))
        assertEquals("bomen, struiken enzovoort.", zeg("bomen, struiken enz."))
        assertEquals("een gebied van 5 kilometer.", zeg("een gebied van 5 km."))
        assertEquals("punt m blijft staan", zeg("punt m blijft staan"))
    }

    @Test
    fun artikelnummersZijnGeenDuizendtallen() {
        assertEquals("de artikelen 4 punt 101, 4 punt 102a en 4 punt 250.", zeg("de artikelen 4.101, 4.102a en 4.250."))
        assertEquals("artikel 3 kost 4.250 euro", zeg("artikel 3 kost 4.250 euro"))
        assertEquals("1, bij een verbod van 20°C en 20° C", zeg("1°. bij een verbod van 20°C en 20° C"))
    }

    @Test
    fun eigenUitspraakGaatVoor() = assertEquals("de O Z B (bezwaar)", zeg("de OZB (bezwaar)", mapOf("ozb" to "O Z B")))

    @Test
    fun zinnenLopenDoorNaEenAfkorting() {
        val tekst = "Dit staat uitgebreid beschreven in de toelichting bij art. 5 van de wet, zie ook het advies van dhr. J. Jansen. Er zijn bomen, struiken en nog veel meer planten enz. Daarna begint een nieuwe zin over water."
        assertEquals(
            listOf(
                "Dit staat uitgebreid beschreven in de toelichting bij art. 5 van de wet, zie ook het advies van dhr. J. Jansen.",
                "Er zijn bomen, struiken en nog veel meer planten enz.", "Daarna begint een nieuwe zin over water.",
            ),
            Voorleestekst.zinnen(tekst, 400),
        )
        // Ook als de zin op de volgende pagina doorloopt
        assertEquals("5 van de wet.".length, Voorleestekst.vervolg("dit staat uitgebreid in de toelichting bij art.", "5 van de wet. Daarna"))
    }

    @Test
    fun engelseTekstKrijgtGeenNederlandseWoorden() {
        fun en(tekst: String) = Uitspraak.van(tekst.split(' '), mapOf("gemma" to "djemma"), "en").joinToString(" ")
        assertEquals("doctor Smith bought 5 kilometres of rope, for example number 7.", en("Dr. Smith bought 5 km of rope, e.g. No. 7."))
        assertEquals("She said no. The art of max is djemma", en("She said no. The art of max is Gemma"))
        assertEquals("nr. 5 max.", Uitspraak.van(listOf("nr.", "5", "max."), taal = "de").joinToString(" "))
        assertEquals(listOf("Mrs. Jones has answered question No. 5 on page 2.", "She said no. Then she left the building."),
            Voorleestekst.zinnen("Mrs. Jones has answered question No. 5 on page 2. She said no. Then she left the building.", 400))
    }
}
