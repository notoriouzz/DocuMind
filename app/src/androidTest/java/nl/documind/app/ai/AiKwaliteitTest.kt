package nl.documind.app.ai

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import nl.documind.app.DocuMindApp
import nl.documind.app.rag.Bronvraag
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Meet hoe goed de AI vragen over het Omgevingsbesluit beantwoordt, met een vaste lijst vragen waarvan het antwoord bekend is.
 * Draait alleen als je hem expliciet start (duurt minuten en gebruikt het echte model op de telefoon):
 *   gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.ai=1
 *     -Pandroid.testInstrumentationRunnerArguments.class=nl.documind.app.ai.AiKwaliteitTest
 *     -Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true
 * Uitslag in Logcat onder "DocuMindKwaliteit".
 */
@RunWith(AndroidJUnit4::class)
class AiKwaliteitTest {

    /** Vraag + woorden die allemaal in een goed antwoord moeten staan, en (optioneel) woorden waarvan er één moet staan. */
    private data class Testvraag(val vraag: String, val moetBevatten: List<String>, val eenVan: List<String> = emptyList())

    private val vragen = listOf(
        Testvraag("Wie adviseert bij een aanvraag voor een lozingsactiviteit op een oppervlaktewaterlichaam?", listOf("waterschap")),
        // Twee juiste antwoorden: college van B&W (art. 4.20) of, onder voorwaarde, de Minister van BZK (art. 4.27)
        Testvraag("Wie is adviseur bij een aanvraag om een omgevingsvergunning voor een bouwactiviteit?", emptyList(), listOf("burgemeester", "minister van binnenlandse")),
        Testvraag("Waaruit bestaat de Commissie voor de milieueffectrapportage?", listOf("voorzitter", "veertien")),
        Testvraag("Wanneer treden de artikelen van het Omgevingsbesluit in werking?", listOf("koninklijk besluit")),
        Testvraag("Wat moet het voornemen om een verkenning uit te voeren in ieder geval bevatten?", listOf("opgave", "termijn")),
        Testvraag("Hoe hoog is de boete voor te hard rijden op de snelweg?", listOf("niet")),
        // Zelfde vragen in andere woorden (5.7: hier moet zoeken op betekenis helpen)
        Testvraag("Wie geeft advies als een bedrijf afvalwater wil lozen in een rivier of meer?", listOf("waterschap")),
        Testvraag("Vanaf wanneer gelden de regels van dit besluit?", listOf("koninklijk besluit")),
        Testvraag("Wat moet er minimaal in de aankondiging van een onderzoek naar een probleem in de leefomgeving staan?", listOf("opgave", "termijn")),
    )

    private data class Variant(val naam: String, val systeem: String, val temperatuur: Double, val maxFragmenten: Int, val betekenis: Boolean = true)

    @Test
    fun meetKwaliteit() = runBlocking {
        val args = InstrumentationRegistry.getArguments()
        assumeTrue("Alleen met -e ai 1", args.getString("ai") == "1")
        val c = (InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as DocuMindApp).container
        assumeTrue("Geen model", c.llmEngine.laad())

        val varianten = listOf(
            Variant("A oud", Bronvraag.SYSTEEM_OUD, 0.6, 5),
            Variant("B citaat", Bronvraag.SYSTEEM_CITAAT, 0.3, 5),
            Variant("D kort", Bronvraag.SYSTEEM, Bronvraag.TEMPERATUUR, 5),
            Variant("E kort 3 fragm.", Bronvraag.SYSTEEM, Bronvraag.TEMPERATUUR, 3),
            Variant("F kort temp 0.1", Bronvraag.SYSTEEM, 0.1, 3),
            Variant("G kort temp 0.0", Bronvraag.SYSTEEM, 0.0, 3),
            // 5.7: zoals de app nu werkt (hybride) tegenover alleen woorden
            Variant("H hybride", Bronvraag.SYSTEEM, Bronvraag.TEMPERATUUR, 3),
            Variant("I alleen woorden", Bronvraag.SYSTEEM, Bronvraag.TEMPERATUUR, 3, betekenis = false),
        ).filter { v -> args.getString("variant")?.let { v.naam.startsWith(it) } ?: true }

        for (v in varianten) {
            var goed = 0
            var tijd = 0L
            for (t in vragen) {
                val start = System.currentTimeMillis()
                val fragmenten = c.ophaler.fragmenten(t.vraag, documentId = null, maxAantal = v.maxFragmenten, metBetekenis = v.betekenis)
                val antwoord = if (fragmenten.isEmpty()) "Niets gevonden" else
                    c.llmEngine.antwoord(Bronvraag.bericht(t.vraag, fragmenten), systeem = v.systeem, temperatuur = v.temperatuur)
                        .toList().joinToString("")
                val duur = System.currentTimeMillis() - start
                tijd += duur
                val klein = antwoord.lowercase()
                val ok = t.moetBevatten.all { klein.contains(it) } && (t.eenVan.isEmpty() || t.eenVan.any { klein.contains(it) })
                if (ok) goed++
                Log.i(TAG, "[${v.naam}] ${if (ok) "GOED" else "FOUT"} (${duur / 1000.0} s) ${t.vraag}\n    → ${antwoord.replace('\n', ' ').take(300)}")
            }
            Log.i(TAG, "=== [${v.naam}] $goed / ${vragen.size} goed, gemiddeld ${tijd / vragen.size / 1000.0} s per vraag ===")
        }
    }

    private companion object {
        const val TAG = "DocuMindKwaliteit"
    }
}
