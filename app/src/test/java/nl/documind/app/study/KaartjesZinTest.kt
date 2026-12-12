package nl.documind.app.study

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KaartjesZinTest {
    private val tekst = "Artikel 1\n\nEerst dit. De «beslis-\ntermijn» volgens artikel 16.36 is\nacht weken. Daarna dat.\n\n- zonder punt einde\n\nNieuw"

    @Test
    fun begintBijHetCitaatEnStoptBijDePunt() =
        assertEquals("De «beslistermijn» volgens artikel 16.36 is acht weken.", Kaartjes.heleZin(tekst, "de \"beslistermijn\" volgens"))

    @Test
    fun langerCitaatDanEenZinMag() =
        assertEquals("Eerst dit. De «beslistermijn» volgens artikel 16.36 is acht weken.", Kaartjes.heleZin(tekst, "Eerst dit. De beslistermijn"))

    @Test
    fun afbrekenMetSpatieEnWeglatingsstreepje() =
        assertEquals("Een lozingsactiviteit met in- en uitvoer.", Kaartjes.heleZin("Een lozingsacti- viteit met in- en uitvoer. Meer.", "Een lozingsactiviteit"))

    @Test
    fun afkortingIsGeenZinseinde() =
        assertEquals("Ondernemer is ieder die zelfstandig werkt (art. 7 lid 1 Wet OB).", Kaartjes.heleZin("Ondernemer is ieder die zelfstandig werkt (art. 7 lid 1 Wet OB). De rechtsvorm maakt niet uit.", "Ondernemer is ieder die zelfstandig"))

    @Test
    fun nummerVanHetVolgendeLidHoortErNietBij() {
        assertEquals("De voorzitter stelt een werkgroep samen.", Kaartjes.heleZin("1. De voorzitter stelt een werkgroep samen. 2. De secretaris deelt dat mee.", "De voorzitter stelt een werkgroep"))
        assertEquals("De voorzitter handelt volgens art. 7.", Kaartjes.heleZin("De voorzitter handelt volgens art. 7. De secretaris niet.", "De voorzitter handelt volgens"))
    }

    @Test
    fun legeRegelIsOokEenEinde() = assertEquals("zonder punt einde", Kaartjes.heleZin(tekst, "zonder punt einde"))

    @Test
    fun verzonnenOfTeKortGeeftNiets() {
        assertNull(Kaartjes.heleZin(tekst, "De beslistermijn is tien weken"))
        assertNull(Kaartjes.heleZin(tekst, "Eerst dit"))
    }

    @Test
    fun eindelozeZinWordtIngekort() {
        val lang = Kaartjes.heleZin("Dit is een heel lang begin " + "woord ".repeat(200), "Dit is een heel lang begin")!!
        assertTrue(lang.length <= 351 && lang.endsWith("woord…"))
    }
}
