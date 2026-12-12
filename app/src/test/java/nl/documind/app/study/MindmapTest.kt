package nl.documind.app.study

import nl.documind.app.rag.Kop
import org.junit.Assert.assertEquals
import org.junit.Test

class MindmapTest {
    private val wortel = Mindmap.bouw(
        "Wet",
        listOf(Kop(3, "H1", 0), Kop(5, "A1", 1), Kop(7, "Art 1", 2), Kop(5, "A2", 3), Kop(3, "H2", 4), Kop(1, "Toelichting", 5)),
    )

    @Test
    fun koppenOnderElkaar() {
        assertEquals(listOf("H1", "H2", "Toelichting"), wortel.kinderen.map { it.titel })
        assertEquals(listOf("A1", "A2"), wortel.kinderen[0].kinderen.map { it.titel })
        assertEquals(3, wortel.kinderen[0].kinderen[0].kinderen.single().diepte)
    }

    @Test
    fun ingeklapteDelenNemenGeenPlaatsIn() {
        assertEquals(mapOf("Wet" to 1f, "H1" to 0f, "H2" to 1f, "Toelichting" to 2f), Mindmap.plaats(wortel, setOf(0)).associate { it.knoop.titel to it.rij })
        val open = Mindmap.plaats(wortel, setOf(0, 1)).associateBy { it.knoop.titel }
        assertEquals(0.5f, open.getValue("H1").rij) // midden voor A1 en A2
        assertEquals(2f, open.getValue("H2").rij)
        assertEquals(1, open.getValue("A2").ouder)
        // Het document dicht: alleen het document zelf, ook als er daaronder nog iets open staat
        assertEquals(listOf("Wet"), Mindmap.plaats(wortel, setOf(1)).map { it.knoop.titel })
    }
}
