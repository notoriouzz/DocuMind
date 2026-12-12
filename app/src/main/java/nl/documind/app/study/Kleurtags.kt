package nl.documind.app.study

import android.util.Log
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import nl.documind.app.ai.LlmEngine
import nl.documind.app.data.Markeerkleur
import nl.documind.app.data.NotitieRepository

/** Laat het model belangrijke woorden kiezen en geeft ze een kleur naar soort. Alleen woorden die letterlijk in de tekst staan. */
class Kleurtags(private val samenvatter: Samenvatter, private val notities: NotitieRepository, private val llm: LlmEngine) {

    /** [aantal] nieuwe woorden, gekozen uit pagina [van] t/m [tot] (0-based). */
    data class Uitslag(val aantal: Int, val van: Int, val tot: Int)

    /** Kiest woorden uit de tekst vanaf [pagina], zoveel als het model in één keer kan lezen. null = daar staat geen tekst. */
    suspend fun kies(documentId: Long, pagina: Int): Uitslag? {
        val deel = samenvatter.plan(documentId, Keuze.Paginas(pagina, pagina + MAX_PAGINAS - 1)).firstOrNull()?.delen?.firstOrNull() ?: return null
        val start = System.currentTimeMillis()
        val antwoord = llm.antwoord("$OPDRACHT\n\nTekst:\n${deel.tekst}", systeem = SYSTEEM, temperatuur = Samenvatter.TEMPERATUUR, patroon = PATROON).toList().joinToString("")
        val eigen = notities.volgMarkeerwoorden(documentId).first().map { it.woord.lowercase() }
        val woorden = lees(antwoord, deel.tekst).filter { (woord, _) -> woord.lowercase() !in eigen }
        woorden.forEach { (woord, kleur) -> notities.voegMarkeerwoordToe(documentId, woord, kleur, doorAi = true) }
        Log.i(TAG, "${deel.tekst.length} tekens → ${woorden.size} woorden in ${System.currentTimeMillis() - start} ms")
        return Uitslag(woorden.size, deel.paginaVan, deel.paginaTot)
    }

    companion object {
        private const val TAG = "DocuMindKleurtags"
        private const val MAX_PAGINAS = 10
        /** Korter kleurt te veel: "wet" zit ook in "omgevingswet". */
        private const val MIN_TEKENS = 4
        private const val MAX_WOORDEN = 4

        /** Wat de kleuren betekenen; staat ook in de uitleg bij Woorden markeren. Roze blijft vrij voor eigen woorden. */
        private val SOORTEN = mapOf("BEGRIP" to Markeerkleur.GEEL, "NAAM" to Markeerkleur.BLAUW, "GETAL" to Markeerkleur.GROEN)

        private const val SYSTEEM = "Je helpt iemand die een tekst moet leren. Gebruik alleen de gegeven tekst."
        private const val OPDRACHT = "Kies de 6 tot 10 belangrijkste woorden uit deze tekst: vooral vakwoorden die op een toets gevraagd kunnen worden, geen alledaagse woorden. " +
            "Neem elk woord precies zo over als het in de tekst staat, hoogstens 3 woorden bij elkaar, en noem niets dubbel. Schrijf per regel de soort en het woord:\n" +
            "BEGRIP: een vakwoord of belangrijk onderwerp\n" +
            "NAAM: de eigennaam van een persoon, organisatie, wet of plaats\n" +
            "GETAL: een termijn, datum, bedrag of percentage, met de eenheid erbij, zoals \"zes weken\""
        private const val PATROON = """((BEGRIP|NAAM|GETAL): [^\n]+\n){6,10}"""
        private val REGEL = Regex("""(BEGRIP|NAAM|GETAL): ([^\n]+)\n""")

        /**
         * De woorden uit het antwoord die echt in [tekst] staan, als los woord. Een naam zonder hoofdletter telt als begrip,
         * een getal zonder eenheid ("april") zegt te weinig, en van "voorzitter" en "plaatsvervangend voorzitter" blijft de eerste.
         */
        fun lees(antwoord: String, tekst: String): List<Pair<String, Markeerkleur>> =
            REGEL.findAll(antwoord).mapNotNull { m ->
                val woord = m.groupValues[2].trim { !it.isLetterOrDigit() }
                val gevonden = Regex("""(?<![\p{L}\d])${Regex.escape(woord)}(?![\p{L}\d])""", RegexOption.IGNORE_CASE).find(tekst)?.value
                val soort = m.groupValues[1].let { if (it == "NAAM" && gevonden?.any(Char::isUpperCase) != true) "BEGRIP" else it }
                val bruikbaar = gevonden != null && woord.length >= MIN_TEKENS && woord.split(' ').size <= MAX_WOORDEN && (soort != "GETAL" || ' ' in woord)
                if (bruikbaar) woord to SOORTEN.getValue(soort) else null
            }.fold(emptyList()) { goed, nieuw ->
                val dubbel = goed.any { (w, _) -> w.contains(nieuw.first, ignoreCase = true) || nieuw.first.contains(w, ignoreCase = true) }
                if (dubbel) goed else goed + nieuw
            }
    }
}
