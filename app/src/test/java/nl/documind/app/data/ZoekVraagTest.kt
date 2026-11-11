package nl.documind.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ZoekVraagTest {
    @Test fun woordenWordenPrefixEnEn() = assertEquals("\"omgevings*\" \"visie*\"", ZoekVraag.bouw("Omgevings  visie"))
    @Test fun leestekensWordenSpaties() = assertEquals("\"artikel*\" \"10*\" \"7*\"", ZoekVraag.bouw("\"Artikel 10.7*\""))
    @Test fun accentenBlijvenStaan() = assertEquals("\"café*\"", ZoekVraag.bouw("Café!"))
    @Test fun leegGeeftNull() = assertNull(ZoekVraag.bouw("  -- ** "))
    @Test fun maximaalAchtWoorden() = assertEquals(8, ZoekVraag.woorden("a b c d e f g h i j").size)
}
