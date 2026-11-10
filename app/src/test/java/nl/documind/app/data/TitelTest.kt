package nl.documind.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class TitelTest {
    @Test
    fun titelUitBestandsnaam() {
        assertEquals("Burgerlijk Wetboek Boek 1", DocumentImporter.titelUit("Burgerlijk_Wetboek_Boek_1.pdf"))
        assertEquals("Wet", DocumentImporter.titelUit("Wet.PDF"))
        assertEquals("map bestand", DocumentImporter.titelUit("primary:Download/map bestand.pdf"))
        assertEquals("Document", DocumentImporter.titelUit(".pdf"))
    }
}
