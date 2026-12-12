package nl.documind.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class TitelTest {
    @Test
    fun titelUitBestandsnaam() {
        assertEquals("Burgerlijk Wetboek Boek 1", DocumentImporter.titelUit("Burgerlijk_Wetboek_Boek_1.pdf"))
        assertEquals("Wet", DocumentImporter.titelUit("Wet.PDF"))
        assertEquals("map bestand", DocumentImporter.titelUit("primary:Download/map bestand.pdf"))
        assertEquals("Samenvatting les 1", DocumentImporter.titelUit("Samenvatting_les 1.DOCX"))
        assertEquals("Versie 2.0", DocumentImporter.titelUit("Versie 2.0.txt"))
        assertEquals("Document", DocumentImporter.titelUit(".pdf"))
    }
}
