package nl.documind.app.ai

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import nl.documind.app.DocuMindApp
import nl.documind.app.study.Kaartjes
import nl.documind.app.study.Samenvatter
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Flashcards van een paar stukken tekst (± 2 min, alleen met -e ai 1); uitslag in Logcat. Wijzigt niets. */
@RunWith(AndroidJUnit4::class)
class KaartjesKwaliteitTest {
    @Test
    fun vergelijk() = runBlocking {
        assumeTrue("Alleen met -e ai 1", InstrumentationRegistry.getArguments().getString("ai") == "1")
        val c = (InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as DocuMindApp).container
        assumeTrue("Geen model", c.llmEngine.laad())
        val h = c.samenvatter.hoofdstukken(2).firstOrNull { "toelichting › Hoofdstuk 11" in it.titel }
        assumeTrue("Omgevingsbesluit (document 2) staat er niet op", h != null)
        for (deel in h!!.delen.drop(2)) {
            val start = System.currentTimeMillis()
            val uit = c.llmEngine.antwoord(
                Samenvatter.bericht(Kaartjes.OPDRACHT, "Omgevingsbesluit, ${h.titel}", deel.tekst),
                systeem = Kaartjes.SYSTEEM, temperatuur = Samenvatter.TEMPERATUUR, patroon = Kaartjes.PATROON,
            ).toList().joinToString("")
            val ruw = Kaartjes.lees(uit)
            val goed = Kaartjes.controleer(ruw, deel.tekst, emptyList())
            Log.i("DocuMindKwaliteit", "${(System.currentTimeMillis() - start) / 1000.0} s, ${uit.length} tekens, ${goed.size} van ${ruw.size} goed\n$uit\nZinnen: ${goed.joinToString("\n") { it.bronzin }}")
        }
    }
}
