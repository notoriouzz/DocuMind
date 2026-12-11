package nl.documind.app.rag

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class VectorenTest {

    @Test
    fun bytesHeenEnTerug() {
        val v = floatArrayOf(0.5f, -0.25f, 1f, 0f)
        assertArrayEquals(v, Vectoren.naarFloats(Vectoren.naarBytes(v)), 0f)
    }

    @Test
    fun gelijkenisIsInproduct() {
        assertEquals(1.0, Vectoren.gelijkenis(floatArrayOf(0.6f, 0.8f), floatArrayOf(0.6f, 0.8f)), 1e-6)
        assertEquals(0.0, Vectoren.gelijkenis(floatArrayOf(1f, 0f), floatArrayOf(0f, 1f)), 1e-6)
        assertEquals(0.0, Vectoren.gelijkenis(floatArrayOf(1f), floatArrayOf(1f, 0f)), 0.0) // ander model
    }

    @Test
    fun rrfZetStukDatInBeideLijstenHoogStaatBovenaan() {
        // 2 staat in beide lijsten op plaats 2 → wint van 1 en 3 die elk maar in één lijst bovenaan staan
        val uit = Vectoren.rrf(listOf(listOf(1L, 2L, 4L), listOf(3L, 2L, 5L)))
        assertEquals(2L, uit.first().first)
        assertEquals(setOf(1L, 2L, 3L, 4L, 5L), uit.map { it.first }.toSet())
    }
}
