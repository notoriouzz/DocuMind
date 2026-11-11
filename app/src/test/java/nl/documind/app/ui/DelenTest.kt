package nl.documind.app.ui

import nl.documind.app.data.db.NotitieEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class DelenTest {
    @Test
    fun bestandsnaamZonderVerbodenTekens() {
        assertEquals("Wet a b c.pdf", Delen.bestandsnaam("Wet a/b:c?"))
        assertEquals("document.pdf", Delen.bestandsnaam("  /// "))
        assertEquals(80 + 4, Delen.bestandsnaam("x".repeat(200)).length)
    }

    @Test
    fun notitiesOpPaginavolgorde() {
        val notities = listOf(
            NotitieEntity(documentId = 1, paginaNr = 9, tekst = " Let op termijn ", aangemaaktOp = 0, gewijzigdOp = 0),
            NotitieEntity(documentId = 1, paginaNr = 0, tekst = "Begin", aangemaaktOp = 0, gewijzigdOp = 0),
        )
        val tekst = Delen.notitiesAlsTekst("Notities – Wet", setOf(4), notities, { "Pagina ${it + 1}" }, "bladwijzer")
        assertEquals(
            "Notities – Wet\n\nPagina 1:\nBegin\n\nPagina 5 – bladwijzer\n\nPagina 10:\nLet op termijn",
            tekst
        )
    }
}
