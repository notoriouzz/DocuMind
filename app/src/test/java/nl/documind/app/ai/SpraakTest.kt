package nl.documind.app.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class SpraakTest {
    @Test
    fun opnameWordtEenGeldigWavBestand() {
        val wav = Spraak.wav(shortArrayOf(1, -2, 300))
        val b = ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals("RIFF", String(wav, 0, 4))
        assertEquals("WAVEfmt ", String(wav, 8, 8))
        assertEquals(wav.size - 8, b.getInt(4))
        assertEquals(1, b.getShort(22).toInt()) // één kanaal
        assertEquals(16_000, b.getInt(24))
        assertEquals(6, b.getInt(40))
        assertEquals(listOf(1, -2, 300), (0..2).map { b.getShort(44 + it * 2).toInt() })
    }

    @Test
    fun stilteGaatNietNaarHetModel() {
        fun toon(sterkte: Int, van: Int, tot: Int) = ShortArray(16_000) { i -> if (i in van until tot) (if (i % 2 == 0) sterkte else -sterkte).toShort() else 0 }
        assertTrue(Spraak.isStil(shortArrayOf()))
        assertTrue(Spraak.isStil(toon(100, 0, 16_000))) // ruis
        assertTrue(Spraak.isStil(toon(30_000, 0, 500))) // een tik op het scherm
        assertFalse(Spraak.isStil(toon(2_000, 4_000, 12_000)))
    }
}
