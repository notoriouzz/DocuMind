package nl.documind.app.invoer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.random.Random

/** Eén testdocument in alle soorten: test.docx is zelfgemaakt, de rest is daar met LibreOffice van gemaakt. */
class BestandslezerTest {
    @get:Rule val map = TemporaryFolder()

    private fun lees(soort: String) = File("src/androidTest/assets/invoer/test.$soort").let { Bestandslezer.lees(it, it.name) }
    private fun lees(naam: String, inhoud: ByteArray) = Bestandslezer.lees(map.newFile().apply { writeBytes(inhoud) }, naam)
    private fun tekst(b: Blok) = (b as? Blok.Alinea)?.tekst.orEmpty().joinToString("") { it.tekst }.trim()
    private fun koppen(b: List<Blok>) = b.filterIsInstance<Blok.Alinea>().filter { it.kop > 0 }.map { it.kop to tekst(it) }
    private val verwacht = listOf(1 to "Inleiding", 2 to "Een lijst", 1 to "Tabel en afbeelding", 1 to "Slot")

    @Test
    fun wordOpenDocumentEnRtf() {
        for (soort in listOf("docx", "odt", "rtf", "doc")) {
            val b = lees(soort)
            assertEquals(soort, verwacht, koppen(b))
            val zin = b.first { "cursieve" in tekst(it) } as Blok.Alinea
            assertTrue(soort, tekst(zin).startsWith("Dit is vette en cursieve tekst over financiële effecten: café, € 5 en “aanhalingstekens”."))
            val tabel = b.filterIsInstance<Blok.Tabel>().single()
            assertEquals(soort, listOf("Soort", "Tarief", "Uitleg", "Boek", "9%", "Verlaagd tarief"), tabel.rijen.flatten().map { c -> c.tekst.joinToString("") { it.tekst } })
            if (soort == "doc") continue // kent nog geen vet, nummers, noten en afbeeldingen
            assertEquals(soort, "vette", zin.tekst.single { it.vet }.tekst)
            assertEquals(soort, "cursieve", zin.tekst.single { it.cursief }.tekst)
            assertEquals(soort, listOf("• Eerste punt", "• Tweede punt", "1. Stap een", "2. Stap twee"), b.filterIsInstance<Blok.Alinea>().filter { it.inspringen == 1 }.map(::tekst))
            assertEquals(soort, 1, b.count { it is Blok.Afbeelding })
            assertEquals(soort, "[1] Dit is een voetnoot.", tekst(b.last()))
            assertFalse(soort, b.any { "WEGGEHAALD" in tekst(it) })
        }
    }

    /** LibreOffice zet in een e-boek geen echte koppen: ze komen uit de inhoudsopgave. */
    @Test
    fun eboek() = assertEquals(listOf("Section 1", "Inleiding", "Tabel en afbeelding", "Slot"), koppen(lees("epub")).map { it.second })

    @Test
    fun html() {
        val b = lees("x.html", """<!doctype html><html><head><title>Weg</title><style>p{}</style></head><body><h1>Kop &amp; meer</h1>
            <p>Een <b>vet</b>
            woord, 3 < 4 &euro;&nbsp;5<br>nieuwe regel</p><ul><li><p>Een</p></li><li>Twee</li></ul><script>if (a<b) weg()</script>
            <table><tr><th>A</th><th>B</th></tr><tr><td>1</td><td>2</td></tr></table>Los""".toByteArray())
        assertEquals(listOf(1 to "Kop & meer"), koppen(b))
        assertEquals(listOf("Kop & meer", "Een vet woord, 3 < 4 €\u00A05\nnieuwe regel", "• Een", "• Twee", "", "Los"), b.map(::tekst))
        assertEquals(2, (b[4] as Blok.Tabel).rijen.size)
    }

    @Test
    fun markdown() {
        val b = lees("x.md", "# Een\n\nTekst met **vet** en *schuin*\nop twee regels en snake_case_naam.\n\n- punt\n  - dieper\n\n| A | B |\n|---|---|\n| 1 | 2 |\n\nTwee\n---\n[link](http://x.nl)".toByteArray())
        assertEquals(listOf(1 to "Een", 2 to "Twee"), koppen(b))
        assertEquals("Tekst met vet en schuin op twee regels en snake_case_naam.", tekst(b[1]))
        assertEquals(listOf(1, 2), b.filterIsInstance<Blok.Alinea>().map { it.inspringen }.filter { it > 0 })
        assertEquals("link", tekst(b.last()))
    }

    @Test
    fun platteTekstInElkeCodering() {
        for (bytes in listOf("Café\r\ntwee\n\ndrie".toByteArray(), "Café\r\ntwee\n\ndrie".toByteArray(Bestandslezer.WINDOWS), byteArrayOf(-1, -2) + "Café\r\ntwee\n\ndrie".toByteArray(Charsets.UTF_16LE))) {
            assertEquals(listOf("Café\ntwee", "drie"), lees("x.txt", bytes).map(::tekst))
        }
    }

    @Test
    fun beveiligdEnOnbruikbaar() {
        val zip = java.io.ByteArrayOutputStream().also { o -> ZipOutputStream(o).use { z ->
            z.putNextEntry(ZipEntry("META-INF/manifest.xml")); z.write("<a><manifest:encryption-data/></a>".toByteArray())
            z.putNextEntry(ZipEntry("content.xml")); z.write(1)
        } }.toByteArray()
        assertThrows(BeveiligdException::class.java) { lees("x.odt", zip) }
        assertThrows(IOException::class.java) { lees("x.txt", ByteArray(50)) } // foto, programma, …
        assertThrows(IOException::class.java) { lees("x.txt", "  \n ".toByteArray()) }
    }

    /** Kapotte bestanden mogen een fout geven, maar de app niet laten vastlopen. */
    @Test(timeout = 120_000)
    fun beschadigdeBestandenLopenNietVast() {
        val toeval = Random(1)
        for (soort in listOf("docx", "odt", "rtf", "doc", "epub")) {
            val goed = File("src/androidTest/assets/invoer/test.$soort").readBytes()
            repeat(150) { n ->
                val kapot = if (n % 5 == 0) goed.copyOf(toeval.nextInt(goed.size)) else goed.copyOf().also { b -> repeat(8) { b[toeval.nextInt(b.size)] = toeval.nextInt().toByte() } }
                try { lees("x.$soort", kapot) } catch (_: Exception) { }
            }
        }
    }
}
