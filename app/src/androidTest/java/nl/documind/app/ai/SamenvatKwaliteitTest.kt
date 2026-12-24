package nl.documind.app.ai

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import nl.documind.app.DocuMindApp
import nl.documind.app.study.Samenvatplan
import nl.documind.app.study.Samenvatter
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Vergelijkt lengtes en opdrachten op hetzelfde hoofdstuk (± 1 min, alleen met -e ai 1); uitslag in Logcat. Wijzigt niets. */
@RunWith(AndroidJUnit4::class)
class SamenvatKwaliteitTest {
    @Test
    fun vergelijk() = runBlocking {
        assumeTrue("Alleen met -e ai 1", InstrumentationRegistry.getArguments().getString("ai") == "1")
        val c = (InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as DocuMindApp).container
        assumeTrue("Geen model", c.llmEngine.laad())
        val h = c.samenvatter.hoofdstukken(2).firstOrNull { "toelichting › Hoofdstuk 11" in it.titel }
        assumeTrue("Omgevingsbesluit (document 2) staat er niet op", h != null)
        val lang = h!!.delen.joinToString("\n\n") { it.tekst }.take(14_000)
        val kort = h.delen[0].tekst
        val o = Samenvatter.opdrachten(Taal.NEDERLANDS)
        for ((naam, opdracht, tekst) in listOf(
            Triple("nu", o.deel, kort), Triple("lange invoer", o.deel, lang),
        )) {
            val start = System.currentTimeMillis()
            val uit = Samenvatplan.kap(
                c.llmEngine.antwoord(o.bericht(opdracht, "Omgevingsbesluit, ${h.titel}", tekst), systeem = o.systeem, temperatuur = Samenvatter.TEMPERATUUR)
                    .toList().joinToString(""), 6
            )
            val bron = woorden(tekst).toSet()
            Log.i("DocuMindKwaliteit", "[$naam] ${(System.currentTimeMillis() - start) / 1000.0} s, niet in de bron: ${woorden(uit).filter { it.length > 4 && it !in bron }}\n$uit")
        }
    }

    private fun woorden(t: String) = t.replace(Regex("-\\s+"), "").lowercase().split(Regex("[^\\p{L}]+"))
}
