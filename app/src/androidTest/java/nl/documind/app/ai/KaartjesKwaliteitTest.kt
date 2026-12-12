package nl.documind.app.ai

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import nl.documind.app.DocuMindApp
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Flashcards van vier stukken tekst (± 2 min, alleen met -e ai 1); uitslag in Logcat. Wijzigt niets.
 * Met -e doc <id> en -e kop <deel van de titel> kies je een ander document of hoofdstuk.
 */
@RunWith(AndroidJUnit4::class)
class KaartjesKwaliteitTest {
    @Test
    fun flashcards() = runBlocking {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue("Alleen met -e ai 1", args.getString("ai") == "1")
        val c = (InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as DocuMindApp).container
        assumeTrue("Geen model", c.llmEngine.laad())
        val h = c.samenvatter.hoofdstukken(args.getString("doc", "2").toLong()).firstOrNull { args.getString("kop", "toelichting › Hoofdstuk 11") in it.titel }
        assumeTrue("Document of hoofdstuk staat er niet op", h != null)
        for (deel in h!!.delen.take(4)) {
            val start = System.currentTimeMillis()
            val goed = c.kaartjes.bedenk(h.titel, deel.tekst, emptyList())
            Log.i("DocuMindKwaliteit", "${(System.currentTimeMillis() - start) / 1000.0} s, ${goed.size} goed\n" +
                goed.joinToString("\n") { "V: ${it.vraag}\nA: ${it.antwoord}\nZ: ${it.bronzin}" })
        }
    }
}
