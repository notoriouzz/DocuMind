package nl.documind.app.ui.documenten

import nl.documind.app.data.Sortering
import nl.documind.app.data.db.DocumentEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class SorteringTest {

    private fun doc(id: Long, titel: String, toegevoegd: Long, geopend: Long? = null) = DocumentEntity(
        id = id, titel = titel, oorspronkelijkeNaam = "$titel.pdf", bestandspad = "", hash = "$id",
        grootteBytes = 0, aantalPaginas = 1, toegevoegdOp = toegevoegd, laatstGeopendOp = geopend,
    )

    private val lijst = listOf(
        doc(1, "wetboek", toegevoegd = 100),
        doc(2, "Ärztegesetz", toegevoegd = 300, geopend = 50),
        doc(3, "Burgerlijk Wetboek", toegevoegd = 200, geopend = 900),
    )

    @Test
    fun nieuwsteEerst() =
        assertEquals(listOf(2L, 3L, 1L), DocumentenViewModel.sorteer(lijst, Sortering.NIEUWSTE).map { it.id })

    @Test
    fun titelAlfabetischZonderLetOpHoofdlettersEnAccenten() =
        assertEquals(listOf(2L, 3L, 1L), DocumentenViewModel.sorteer(lijst, Sortering.TITEL).map { it.id })

    @Test
    fun laatstGeopendEerstDanNooitGeopendOpDatum() =
        assertEquals(listOf(3L, 2L, 1L), DocumentenViewModel.sorteer(lijst, Sortering.LAATST_GEOPEND).map { it.id })
}
