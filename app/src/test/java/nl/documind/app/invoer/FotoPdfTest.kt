package nl.documind.app.invoer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class FotoPdfTest {
    /** Een PDF-lezer zoekt elk onderdeel op de plek die in de tabel staat; één byte ernaast en het bestand is kapot. */
    @Test
    fun tabelWijstNaarDeOnderdelen() {
        val uit = ByteArrayOutputStream()
        FotoPdf.schrijf(uit, 2) { FotoPdf.Foto(ByteArray(100 + it) { b -> b.toByte() }, 30, if (it == 0) 40 else 20) }
        val pdf = uit.toString("ISO-8859-1")
        val tabel = pdf.substringAfter("startxref\n").substringBefore('\n').toInt()
        assertTrue(pdf.startsWith("xref\n0 9\n", tabel))
        Regex("(\\d{10}) 00000 n ").findAll(pdf).forEachIndexed { i, m -> assertTrue("onderdeel ${i + 1}", pdf.startsWith("${i + 1} 0 obj", m.groupValues[1].toInt())) }
        // Staande foto op A4-breedte, liggende op A4-lengte
        assertEquals(listOf("595 793", "842 561"), Regex("MediaBox \\[0 0 (\\d+ \\d+)]").findAll(pdf).map { it.groupValues[1] }.toList())
    }
}
