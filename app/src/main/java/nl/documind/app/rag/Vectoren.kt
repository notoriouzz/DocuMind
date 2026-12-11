package nl.documind.app.rag

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Rekenwerk voor zoeken op betekenis (5.7). Een "vector" is een rij getallen die de betekenis van een tekst vastlegt;
 * het zoekmodel maakt ze genormaliseerd, dus het inproduct is meteen de gelijkenis (1 = zelfde betekenis).
 */
object Vectoren {

    /** Vector → bytes voor de database (4 bytes per getal, little-endian). */
    fun naarBytes(v: FloatArray): ByteArray {
        val b = ByteBuffer.allocate(v.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        v.forEach { b.putFloat(it) }
        return b.array()
    }

    fun naarFloats(bytes: ByteArray): FloatArray {
        val b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        return FloatArray(bytes.size / 4) { b.getFloat() }
    }

    /** Gelijkenis van twee genormaliseerde vectoren (inproduct). Verschillende lengte = 0 (ander model). */
    fun gelijkenis(a: FloatArray, b: FloatArray): Double {
        if (a.size != b.size) return 0.0
        var som = 0.0
        for (i in a.indices) som += a[i] * b[i]
        return som
    }

    /**
     * Reciprocal Rank Fusion: ranglijsten samenvoegen. Elk stuk krijgt per lijst 1 / ([k] + plaats);
     * wie in beide lijsten hoog staat, wint. [k] = 60 is de gebruikelijke waarde.
     * Uit: (id, score), beste eerst.
     */
    fun rrf(lijsten: List<List<Long>>, k: Int = 60): List<Pair<Long, Double>> {
        val score = HashMap<Long, Double>()
        for (lijst in lijsten) lijst.forEachIndexed { plaats, id -> score[id] = (score[id] ?: 0.0) + 1.0 / (k + plaats + 1) }
        return score.entries.sortedByDescending { it.value }.map { it.key to it.value }
    }
}
