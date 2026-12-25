package nl.documind.app.ui.viewer

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class SysteemStemTest {
    @Test
    fun taalcodeVanDrieLettersWordtTwee() {
        assertEquals("nl", SysteemStem.taalcode(Locale.forLanguageTag("nl-NL")))
        assertEquals("nl", SysteemStem.taalcode(Locale.of("nld", "NLD")))
        assertEquals("de", SysteemStem.taalcode(Locale.of("deu")))
        assertEquals("yue", SysteemStem.taalcode(Locale.of("yue")))
    }
}
