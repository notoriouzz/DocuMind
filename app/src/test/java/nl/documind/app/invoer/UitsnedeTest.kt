package nl.documind.app.invoer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UitsnedeTest {
    private fun Uitsnede.sleepVan(x: Float, y: Float, dx: Float, dy: Float) = sleep(pak(x, y, 0.05f, 0.05f)!!, dx, dy)

    @Test
    fun hoekRandEnMidden() {
        val hoek = Uitsnede().sleepVan(0.01f, 0.01f, 0.2f, 0.3f)
        assertEquals(Uitsnede(0.2f, 0.3f, 1f, 1f), hoek)
        assertEquals(Uitsnede(0.2f, 0.3f, 0.5f, 1f), hoek.sleepVan(1f, 0.6f, -0.5f, 0.4f)) // rechterrand: alleen opzij
        // Midden: het hele kader schuift mee, tot de rand van de foto
        val kader = Uitsnede(0.25f, 0.25f, 0.5f, 0.5f)
        assertEquals(Uitsnede(0.75f, 0f, 1f, 0.25f), kader.sleepVan(0.37f, 0.37f, 2f, -2f))
        assertNull(kader.pak(0.8f, 0.8f, 0.05f, 0.05f))
    }

    @Test
    fun blijftBinnenDeFotoEnWordtNooitLeeg() {
        var s = Uitsnede()
        val toeval = java.util.Random(1)
        repeat(5000) {
            val g = s.pak(toeval.nextFloat(), toeval.nextFloat(), 0.05f, 0.05f) ?: return@repeat
            s = s.sleep(g, toeval.nextFloat() * 2 - 1, toeval.nextFloat() * 2 - 1)
            assertTrue("$s", s.links >= 0 && s.boven >= 0 && s.rechts <= 1.0001f && s.onder <= 1.0001f && s.rechts - s.links > 0.099f && s.onder - s.boven > 0.099f)
        }
    }
}
