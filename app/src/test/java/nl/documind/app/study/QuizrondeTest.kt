package nl.documind.app.study

import nl.documind.app.data.db.KaartjeEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class QuizrondeTest {
    private fun kaartje(id: Long, antwoord: String, bron: String = "bron $id") =
        KaartjeEntity(id = id, stapelId = 1, vraag = "vraag $id", antwoord = antwoord, bronzin = bron, paginaNr = 0)

    private val woorden = listOf("fiets", "boom", "huis", "water", "steen", "vogel", "tafel", "regen", "brood", "kaars", "molen", "schip")
    private val stapel = woorden.mapIndexed { i, w -> kaartje(i + 1L, "Antwoord $i: $w") }

    @Test
    fun goedeAntwoordEnDrieAndere() {
        val ronde = Quizronde.maak(stapel, toeval = Random(1))
        assertEquals(Quizronde.PER_RONDE, ronde.size)
        ronde.forEach { v ->
            assertEquals(4, v.opties.distinct().size)
            assertTrue(v.kaartje.antwoord in v.opties)
        }
    }

    @Test
    fun geenKeuzeDieOokGoedKanZijn() {
        val fiets = kaartje(50, "De rode fiets staat buiten")
        val bijnaGelijk = kaartje(51, "Buiten staat de rode fiets.")
        val zelfdeBron = kaartje(52, "Iets heel anders", bron = "bron 50")
        repeat(20) { i ->
            val v = Quizronde.maak(stapel + fiets + bijnaGelijk + zelfdeBron, listOf(fiets), Random(i)).single()
            assertFalse(bijnaGelijk.antwoord in v.opties)
            assertFalse(zelfdeBron.antwoord in v.opties)
        }
    }

    @Test
    fun getalTussenGetallen() {
        val termijnen = listOf("14 dagen", "6 weken", "3 maanden", "21 uur", "5 jaar", "8 kwartalen", "2 eeuwen").mapIndexed { i, a -> kaartje(100L + i, a) }
        val v = Quizronde.maak(termijnen + listOf("ja", "nee", "soms").mapIndexed { i, a -> kaartje(200L + i, a) }, listOf(termijnen[0]), Random(3)).single()
        assertTrue(v.opties.all { o -> o.any(Char::isDigit) })
    }

    @Test
    fun jaNeeTussenJaNee() {
        val jaNee = listOf("Ja, dat mag", "Nee, het huis", "Nee. Altijd water", "Ja: de steen", "Nee, een vogel", "Ja, regen", "Nee: brood").mapIndexed { i, a -> kaartje(100L + i, a) }
        val v = Quizronde.maak(stapel + jaNee, listOf(jaNee[0]), Random(3)).single()
        assertTrue(v.opties.all { it.startsWith("Ja") || it.startsWith("Nee") })
    }

    @Test
    fun teKleineStapelGeeftGeenVragen() {
        assertTrue(Quizronde.maak(stapel.take(2)).isEmpty())
        assertEquals(3, Quizronde.maak(stapel.take(3)).size)
    }
}
