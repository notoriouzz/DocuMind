package nl.documind.app.ui.zoeken

import androidx.compose.ui.graphics.Color
import nl.documind.app.data.db.Zoektreffer
import org.junit.Assert.assertEquals
import org.junit.Test

class FragmentTest {
    @Test
    fun witruimteWordtEenSpatie() {
        val fragment = "…activiteiten   leefomgeving\nwaarin een ${Zoektreffer.BEGIN}vergunning${Zoektreffer.EIND}  is…"
        val tekst = fragmentMetMarkering(fragment, Color.Green)
        assertEquals("…activiteiten leefomgeving waarin een vergunning is…", tekst.text)
        assertEquals(1, tekst.spanStyles.size)
        assertEquals("vergunning", tekst.text.substring(tekst.spanStyles[0].start, tekst.spanStyles[0].end))
    }
}
