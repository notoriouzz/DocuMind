package nl.documind.app.study

import nl.documind.app.data.Markeerkleur
import org.junit.Assert.assertEquals
import org.junit.Test

class KleurtagsTest {
    @Test
    fun alleenWoordenDieLetterlijkInDeTekstStaan() {
        val tekst = "Het bevoegd gezag beslist binnen acht weken over de omgevingsvergunning. De minister kan dit verlengen."
        val antwoord = "BEGRIP: omgevingsvergunning\nBEGRIP: vergunning\nNAAM: Minister\nGETAL: \"acht weken\".\nBEGRIP: bestemmingsplan\n" +
            "BEGRIP: gezag beslist binnen acht weken\nBEGRIP: dit\nBEGRIP: Omgevingsvergunning\nGETAL: acht\nGETAL: weken\nNAAM: afgekap"
        assertEquals(
            // Niet: "vergunning" (alleen als deel van een woord), verzonnen, te lang, te kort, dubbel of afgekapt
            listOf("omgevingsvergunning" to Markeerkleur.GEEL, "Minister" to Markeerkleur.GEEL, "acht weken" to Markeerkleur.GROEN),
            Kleurtags.lees(antwoord, tekst)
        )
    }

    @Test
    fun naamHeeftEenHoofdletterEnOverlapGaatWeg() {
        val tekst = "De Raad van State hoort de plaatsvervangend voorzitter en de voorzitter vóór 1 april."
        assertEquals(
            listOf("Raad van State" to Markeerkleur.BLAUW, "voorzitter" to Markeerkleur.GEEL, "1 april" to Markeerkleur.GROEN),
            Kleurtags.lees("NAAM: Raad van State\nNAAM: voorzitter\nBEGRIP: plaatsvervangend voorzitter\nGETAL: 1 april\nGETAL: april\n", tekst)
        )
    }
}
