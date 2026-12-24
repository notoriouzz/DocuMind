package nl.documind.app.ai

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import nl.documind.app.DocuMindApp
import nl.documind.app.rag.Bronvraag
import nl.documind.app.rag.Fragment
import nl.documind.app.study.Samenvatter
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Antwoordt en samenvat de AI in de juiste taal? Met verzonnen brieven, dus zonder iets aan je documenten te doen (± 2 min, alleen met -e ai 1); uitslag in Logcat. */
@RunWith(AndroidJUnit4::class)
class TaalKwaliteitTest {
    private val c = (InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as DocuMindApp).container
    private var goed = 0
    private var totaal = 0

    @Test
    fun meet() = runBlocking<Unit> {
        assumeTrue("Alleen met -e ai 1", InstrumentationRegistry.getArguments().getString("ai") == "1")
        assumeTrue("Geen model", c.llmEngine.laad())
        // Samenvatten in de taal van de brief
        for ((taal, brief) in BRIEVEN) stap("samenvatten", taal, "250") {
            val o = Samenvatter.opdrachten(Taal.herken(brief))
            antwoord(o.bericht(o.deel, "Brief", brief), o.systeem)
        }
        // Vraag in de ene taal, brief in de andere
        for ((taal, van, vraag) in VRAGEN) stap("vraag over $van-brief: $vraag", taal, "250") {
            antwoord(Bronvraag.bericht(vraag, fragment(van), Taal.vanAntwoord(vraag)), Bronvraag.systeem(Taal.vanAntwoord(vraag)))
        }
        // Doorpraten over een samenvatting, met wisselen van taal en een uitdrukkelijk verzoek
        val eerder = mutableListOf<ChatBericht>()
        for ((taal, vraag) in GESPREK) stap("gesprek: $vraag", taal, "") {
            val t = Taal.vanAntwoord(vraag, eerder.filter { it.vanGebruiker }.map { it.tekst })
            antwoord(Bronvraag.bericht(vraag, fragment("nl"), t, SAMENVATTING), Bronvraag.systeemSamenvatting(t), Gesprekregels.inkorten(eerder, 1500))
                .also { eerder += ChatBericht(true, vraag); eerder += ChatBericht(false, it) }
        }
        Log.i(TAG, "=== $goed / $totaal goed ===")
    }

    private fun fragment(taal: String) = listOf(Fragment(1, "Brief", 0, 0, "", BRIEVEN.getValue(taal), 1.0))

    private suspend fun antwoord(vraag: String, systeem: String, eerder: List<ChatBericht> = emptyList()) =
        c.llmEngine.antwoord(vraag, systeem = systeem, eerder = eerder, temperatuur = 0.1).toList().joinToString("").trim()

    /** Goed = in taal [taal], en met [bevat] erin. Een letterlijk citaat uit de brief telt niet mee voor de taal. */
    private suspend fun stap(naam: String, taal: String, bevat: String, doe: suspend () -> String) {
        val start = System.currentTimeMillis()
        val uit = doe()
        val herkend = Taal.herken(uit.replace(Regex("[\"“„«][^\"”“»]*[\"”“»]"), " "))
        val ok = (herkend == taal || herkend == null) && bevat in uit // null: te kort om te meten, zelf even lezen
        totaal++; if (ok) goed++
        Log.i(TAG, "${if (ok) "GOED" else "FOUT"} [$naam] moet $taal, is $herkend (${(System.currentTimeMillis() - start) / 1000.0} s)\n    → ${uit.replace('\n', ' ').take(500)}")
    }

    private companion object {
        const val TAG = "DocuMindKwaliteit"
        val BRIEVEN = mapOf(
            "nl" to "Geachte bewoner, op 3 maart 2027 vervangen wij de waterleiding in uw straat. U heeft die dag tussen 9.00 en 15.00 uur geen water. " +
                "Heeft u schade door het werk, dan kunt u tot 1 april 2027 een vergoeding van hoogstens 250 euro aanvragen via het formulier op onze website. Stuur altijd foto's en de rekening mee. Met vriendelijke groet, Waterbedrijf Voorbeeldstad",
            "en" to "Dear resident, your parking permit expires on 30 June 2027. To renew it, please send us a copy of your vehicle registration before 15 May 2027 and pay the yearly fee of 250 pounds. " +
                "If you do not renew the permit in time, you may receive a fine for parking in your street. You can pay by bank transfer or at the town hall. Yours sincerely, Example Town Council",
            "de" to "Sehr geehrte Damen und Herren, wir haben Ihren Antrag auf eine Garage erhalten. Bitte zahlen Sie die Kaution von 250 Euro bis zum 10. Mai 2027 auf unser Konto. " +
                "Danach erhalten Sie den Schlüssel in unserem Büro. Wenn Sie nicht rechtzeitig zahlen, vergeben wir die Garage an die nächste Person auf der Liste. Mit freundlichen Grüßen, Beispiel Wohnbau",
            "fr" to "Madame, Monsieur, votre abonnement à la bibliothèque se termine le 31 août 2027. Pour le renouveler, vous devez envoyer le formulaire et payer 250 euros avant le 15 juillet 2027. " +
                "Si vous ne payez pas à temps, vous ne pourrez plus emprunter de livres. Nous restons à votre disposition pour toute question. La bibliothèque d'Exempleville",
        )
        val VRAGEN = listOf(
            Triple("nl", "nl", "Hoeveel vergoeding kan ik krijgen?"), Triple("en", "nl", "How much compensation can I get?"),
            Triple("nl", "en", "Hoeveel kost de vergunning per jaar?"), Triple("nl", "de", "Hoe hoog is de borg?"),
            Triple("de", "nl", "Wie viel Entschädigung kann ich bekommen?"), Triple("tr", "nl", "Ne kadar tazminat alabilirim ve bunun için ne yapmam gerekiyor?"),
            Triple("pl", "nl", "Ile odszkodowania mogę dostać i co muszę zrobić?"), Triple("en", "nl", "Hoeveel vergoeding kan ik krijgen? Geef het antwoord in het Engels."),
        )
        const val SAMENVATTING = "- Op 3 maart 2027 is er tussen 9.00 en 15.00 uur geen water door werk aan de waterleiding.\n- Bij schade kunt u tot 1 april 2027 hoogstens 250 euro vergoeding aanvragen."
        val GESPREK = listOf("nl" to "Wat moet ik doen als ik schade heb?", "en" to "And when is there no water?", "nl" to "Leg het eerste punt uit in makkelijke taal", "ar" to "Vertaal de samenvatting naar het Arabisch", "nl" to "Wat moet ik meesturen?")
    }
}
