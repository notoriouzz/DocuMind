package nl.documind.app.ui.instellingen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LicentietekstTest {

    @Test
    fun regelsBinnenEenAlineaGaanAanElkaar() {
        assertEquals("Een zin die doorloopt.\n\nNieuwe alinea.", zonderAfbrekingen("  Een zin\r\n  die doorloopt.\r\n\r\n\r\nNieuwe alinea.\n"))
    }

    @Test
    fun opsommingBlijftPerRegel() {
        assertEquals("Voorwaarden:\n1. Eerste punt gaat door.\n2. Tweede.", zonderAfbrekingen("Voorwaarden:\n1. Eerste punt\n   gaat door.\n2. Tweede."))
    }

    /** Er mag geen woord uit een licentie verdwijnen. */
    @Test
    fun allewoordenBlijvenStaan() {
        val bestanden = File("src/main/assets/licenties").listFiles()!!
        assertTrue(bestanden.size >= 7)
        bestanden.forEach { f ->
            val woorden = { s: String -> s.split(Regex("\\s+")).filter { it.isNotEmpty() } }
            assertEquals(f.name, woorden(f.readText()), woorden(zonderAfbrekingen(f.readText())))
        }
    }
}
