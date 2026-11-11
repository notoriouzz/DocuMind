package nl.documind.app.ui.bibliotheek

import nl.documind.app.data.DocumentWeergave
import nl.documind.app.data.Zoeken
import nl.documind.app.data.db.DocumentEntity
import nl.documind.app.data.db.TagEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BibliotheekFilterTest {

    private val recht = TagEntity(id = 1, naam = "recht")

    private fun w(id: Long, titel: String, favoriet: Boolean = false, mapId: Long? = null, tags: List<TagEntity> = emptyList()) =
        DocumentWeergave(
            DocumentEntity(
                id = id, titel = titel, oorspronkelijkeNaam = "", bestandspad = "", hash = "$id",
                grootteBytes = 0, aantalPaginas = 1, toegevoegdOp = 0, favoriet = favoriet, mapId = mapId,
            ),
            mapNaam = null, tags = tags,
        )

    private val alle = listOf(
        w(1, "Burgerlijk Wetboek Boek 1", mapId = 10, tags = listOf(recht)),
        w(2, "Wetboek van Strafrecht", favoriet = true),
        w(3, "Ärztegesetz", mapId = 10),
    )

    private fun ids(f: Filter, term: String = "") = BibliotheekViewModel.filterLijst(alle, term, f).map { it.document.id }

    @Test fun allesAlfabetisch() = assertEquals(listOf(3L, 1L, 2L), ids(Filter.Alles))
    @Test fun favorieten() = assertEquals(listOf(2L), ids(Filter.Favorieten))
    @Test fun inMap() = assertEquals(listOf(3L, 1L), ids(Filter.InMap(10)))
    @Test fun metTag() = assertEquals(listOf(1L), ids(Filter.MetTag(1)))
    @Test fun zoekenMetMeerdereWoorden() = assertEquals(listOf(1L), ids(Filter.Alles, "boek  burgerlijk"))
    @Test fun zoekenZonderAccenten() = assertEquals(listOf(3L), ids(Filter.Alles, "arzte"))
    @Test fun zoekenEnFilterSamen() = assertEquals(emptyList<Long>(), ids(Filter.Favorieten, "burgerlijk"))

    @Test
    fun normaliseren() {
        assertEquals("arztegesetz", Zoeken.normaliseer("  Ärztegesetz "))
        assertTrue(Zoeken.past("Café-regels", "CAFE"))
        assertFalse(Zoeken.past("Wetboek", "strafrecht"))
    }
}
