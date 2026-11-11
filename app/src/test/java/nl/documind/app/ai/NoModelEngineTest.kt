package nl.documind.app.ai

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Test

/** Unit test: draait op de pc, zonder telefoon. */
class NoModelEngineTest {

    private val engine = NoModelEngine()

    @Test
    fun isNietBeschikbaar() {
        assertFalse(engine.isBeschikbaar)
        assertNotNull(engine.redenNietBeschikbaar)
    }

    @Test
    fun genereerGeeftDuidelijkeFout() {
        assertThrows(IllegalStateException::class.java) {
            runBlocking { engine.antwoord("Hallo").collect { } }
        }
    }
}
