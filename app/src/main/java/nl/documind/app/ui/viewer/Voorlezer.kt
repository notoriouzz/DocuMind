package nl.documind.app.ui.viewer

import android.content.Context
import android.content.Intent
import android.provider.Settings
import kotlinx.coroutines.delay
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.documind.app.pdf.woorden
import java.util.Locale

/** Wat de voorleesbalk moet tonen. */
data class VoorleesStatus(
    val stand: Stand = Stand.UIT,
    /** Pagina die nu voorgelezen wordt (0-based); -1 = geen. */
    val pagina: Int = -1,
    val snelheid: Float = 1f,
    /** Zin die nu uitgesproken wordt (leeg = geen), om te markeren. */
    val zin: String = "",
    /** Woord van [zin] (zie [woorden]) dat nu klinkt; -1 = onbekend, dan de hele zin markeren. */
    val woord: Int = -1,
) {
    enum class Stand {
        UIT,
        /** Voorleesprogramma wordt gestart. */
        STARTEN,
        LEZEN,
        GEPAUZEERD,
        /** Er staat geen voorleesprogramma op de telefoon. */
        GEEN_PROGRAMMA,
        /** Wel een programma, maar zonder Nederlandse stem. */
        GEEN_NEDERLANDS,
        /** Einde van het document bereikt. */
        KLAAR,
    }
}

/**
 * Leest de tekst van een document voor. Eerst met de ingebouwde stem ([IngebouwdeStem], 5.8); zit die niet in de app
 * of laadt hij niet, dan met de Android-voorleesfunctie (TextToSpeech) en elk geïnstalleerd voorleesprogramma.
 * Leest pagina voor pagina; zo kan de viewer meescrollen en kun je pauzeren en verdergaan.
 *
 * @param paginaTekst geeft de opgeslagen tekst van een pagina (null/leeg = overslaan).
 */
class Voorlezer(
    context: Context,
    private val scope: CoroutineScope,
    private val aantalPaginas: Int,
    private val paginaTekst: suspend (Int) -> String?,
) {
    private val _status = MutableStateFlow(VoorleesStatus())
    val status: StateFlow<VoorleesStatus> = _status.asStateFlow()

    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private var klaarVoorGebruik = false
    private var wachtendeStart: Int? = null
    /** Ingebouwde stem: eenmalig laden; null-uitslag = Android-voorleesfunctie gebruiken. */
    private var stemLader: Deferred<IngebouwdeStem?>? = null
    private var stem: IngebouwdeStem? = null
    /** De ingebouwde stem gaf voor een hele pagina geen geluid: verder met de Android-voorleesfunctie. */
    private var stemWerktNiet = false
    /** Lopende pagina met de ingebouwde stem (annuleren = pauze/stop). */
    private var leesTaak: Job? = null
    /** Zinnen van de pagina die nu gelezen wordt (index = nummer in het utterance-id). */
    @Volatile private var paginaZinnen: Pair<Int, List<String>> = -1 to emptyList()

    /** Start (of hervat) bij [vanafPagina]. Laadt eerst de stem als dat nog niet gebeurd is. */
    fun start(vanafPagina: Int) {
        val lader = stemLader ?: scope.async { IngebouwdeStem.maak(appContext) }.also {
            stemLader = it
            _status.update { s -> s.copy(stand = VoorleesStatus.Stand.STARTEN) }
        }
        scope.launch {
            stem = lader.await()?.takeIf { !stemWerktNiet }
            if (stem != null) leesPagina(vanafPagina) else startSysteem(vanafPagina)
        }
    }

    /** Android-voorleesfunctie: start het voorleesprogramma als dat nog niet loopt. */
    private fun startSysteem(vanafPagina: Int) {
        val t = tts
        if (t == null) {
            // Geen enkel voorleesprogramma? Dan antwoordt Android nooit; vooraf controleren.
            val programma = voorkeursProgramma()
            if (programma == null) {
                _status.update { it.copy(stand = VoorleesStatus.Stand.GEEN_PROGRAMMA) }
                return
            }
            _status.update { it.copy(stand = VoorleesStatus.Stand.STARTEN) }
            wachtendeStart = vanafPagina
            tts = TextToSpeech(appContext, { resultaat -> opgestart(resultaat) }, programma)
            // Extra zekerheid: na 5 seconden nog niets gehoord → uitleg tonen
            scope.launch {
                delay(5_000)
                if (_status.value.stand == VoorleesStatus.Stand.STARTEN && !klaarVoorGebruik) {
                    sluit()
                    _status.update { it.copy(stand = VoorleesStatus.Stand.GEEN_PROGRAMMA) }
                }
            }
            return
        }
        if (!klaarVoorGebruik) { wachtendeStart = vanafPagina; return }
        leesPagina(vanafPagina)
    }

    fun pauzeer() {
        tts?.stop()
        leesTaak?.cancel()
        _status.update { if (it.stand == VoorleesStatus.Stand.LEZEN) it.copy(stand = VoorleesStatus.Stand.GEPAUZEERD) else it }
    }

    fun zetSnelheid(snelheid: Float) {
        _status.update { it.copy(snelheid = snelheid) }
        tts?.setSpeechRate(snelheid)
        // Lopende pagina opnieuw beginnen op de nieuwe snelheid
        val s = _status.value
        if (s.stand == VoorleesStatus.Stand.LEZEN && s.pagina >= 0) leesPagina(s.pagina)
    }

    /** Helemaal stoppen; het voorleesprogramma blijft klaarstaan tot [sluit]. */
    fun stop() {
        tts?.stop()
        leesTaak?.cancel()
        _status.update { it.copy(stand = VoorleesStatus.Stand.UIT, pagina = -1, zin = "", woord = -1) }
    }

    /** Opruimen (bij het verlaten van de viewer). */
    fun sluit() {
        leesTaak?.cancel()
        stem?.sluit()
        stem = null
        stemLader = null
        tts?.stop()
        tts?.shutdown()
        tts = null
        klaarVoorGebruik = false
    }

    /**
     * Het voorleesprogramma (TTS-dienst) dat we gebruiken: de standaard uit de Android-instellingen, anders het eerste
     * dat op de telefoon staat; null als er geen is. Zonder standaard kiest Android zelf alleen een systeemprogramma,
     * dus SherpaTTS op een telefoon zonder Google (LineageOS) zou dan nooit starten.
     */
    private fun voorkeursProgramma(): String? {
        val alle = appContext.packageManager
            .queryIntentServices(Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE), 0)
            .map { it.serviceInfo.packageName }
        val standaard = Settings.Secure.getString(appContext.contentResolver, Settings.Secure.TTS_DEFAULT_SYNTH)
        return standaard?.takeIf { it in alle } ?: alle.firstOrNull()
    }

    private fun opgestart(resultaat: Int) {
        val t = tts ?: return
        if (resultaat != TextToSpeech.SUCCESS || t.engines.isEmpty()) {
            _status.update { it.copy(stand = VoorleesStatus.Stand.GEEN_PROGRAMMA) }
            return
        }
        val taal = t.setLanguage(Locale.forLanguageTag("nl-NL"))
        if (taal == TextToSpeech.LANG_MISSING_DATA || taal == TextToSpeech.LANG_NOT_SUPPORTED) {
            _status.update { it.copy(stand = VoorleesStatus.Stand.GEEN_NEDERLANDS) }
            return
        }
        t.setSpeechRate(_status.value.snelheid)
        t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            // Deze zin begint nu → doorgeven, zodat de viewer hem kan markeren
            override fun onStart(utteranceId: String) = meld(utteranceId) { -1 }
            // Niet elk voorleesprogramma geeft door bij welk woord het is; anders blijft de hele zin gemarkeerd
            override fun onRangeStart(utteranceId: String, start: Int, end: Int, frame: Int) =
                meld(utteranceId) { zin -> zin.take(start + 1).woorden().size - 1 }

            private fun meld(utteranceId: String, woord: (String) -> Int) {
                val delen = utteranceId.removeSuffix(LAATSTE).split('-')
                val p = delen.getOrNull(0)?.toIntOrNull() ?: return
                val i = delen.getOrNull(1)?.toIntOrNull() ?: return
                val (zp, zinnen) = paginaZinnen
                if (zp == p) zinnen.getOrNull(i)?.let { zin -> _status.update { it.copy(zin = zin, woord = woord(zin)) } }
            }
            override fun onDone(utteranceId: String) {
                // Laatste stuk van een pagina klaar → volgende pagina
                if (utteranceId.endsWith(LAATSTE)) {
                    val volgende = utteranceId.substringBefore('-').toInt() + 1
                    if (_status.value.stand == VoorleesStatus.Stand.LEZEN) leesPagina(volgende)
                }
            }
            @Deprecated("Verplicht voor oudere Android-versies")
            override fun onError(utteranceId: String) = Unit
            override fun onError(utteranceId: String, errorCode: Int) = Unit
        })
        klaarVoorGebruik = true
        wachtendeStart?.let { wachtendeStart = null; leesPagina(it) }
    }

    /** Leest pagina [nr]; pagina's zonder tekst worden overgeslagen. */
    private fun leesPagina(nr: Int) {
        stem?.let { leesMetStem(it, nr); return }
        scope.launch {
            var p = nr
            var tekst: String? = null
            while (p < aantalPaginas) {
                tekst = paginaTekst(p)?.takeIf { it.isNotBlank() }
                if (tekst != null) break
                p++
            }
            val t = tts ?: return@launch
            if (tekst == null) {
                _status.update { it.copy(stand = VoorleesStatus.Stand.KLAAR, pagina = -1, zin = "", woord = -1) }
                return@launch
            }
            // Zin voor zin uitspreken: zo weten we steeds welke zin klinkt
            val stukken = zinnen(tekst, TextToSpeech.getMaxSpeechInputLength() - 100)
            paginaZinnen = p to stukken
            _status.update { it.copy(stand = VoorleesStatus.Stand.LEZEN, pagina = p, zin = "", woord = -1) }
            stukken.forEachIndexed { i, stuk ->
                val id = if (i == stukken.lastIndex) "$p-$i$LAATSTE" else "$p-$i"
                t.speak(stuk, if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, id)
            }
        }
    }

    /** Pagina [nr] met de ingebouwde stem; daarna vanzelf de volgende pagina. */
    private fun leesMetStem(s: IngebouwdeStem, nr: Int) {
        leesTaak?.cancel()
        leesTaak = scope.launch {
            var p = nr
            var tekst: String? = null
            while (p < aantalPaginas) {
                tekst = paginaTekst(p)?.takeIf { it.isNotBlank() }
                if (tekst != null) break
                p++
            }
            if (tekst == null) {
                _status.update { it.copy(stand = VoorleesStatus.Stand.KLAAR, pagina = -1, zin = "", woord = -1) }
                return@launch
            }
            val stukken = zinnen(tekst, STEM_MAX_TEKENS)
            paginaZinnen = p to stukken
            _status.update { it.copy(stand = VoorleesStatus.Stand.LEZEN, pagina = p, zin = "", woord = -1) }
            val gesproken = s.spreek(stukken, _status.value.snelheid) { i, w -> _status.update { it.copy(zin = stukken[i], woord = w) } }
            if (gesproken == 0) {
                // Geen geluid (stem kapot of tekst onuitspreekbaar): niet door alle pagina's vliegen, maar overschakelen
                android.util.Log.w("DocuMindStem", "Geen geluid op pagina $p: verder met de Android-voorleesfunctie")
                stemWerktNiet = true
                stem = null
                startSysteem(p)
                return@launch
            }
            if (_status.value.stand == VoorleesStatus.Stand.LEZEN) leesMetStem(s, p + 1)
        }
    }

    companion object {
        private const val LAATSTE = "-einde"
        /** Langste stuk voor de ingebouwde stem: korte stukken = snelle start en nauwkeurig markeren. */
        private const val STEM_MAX_TEKENS = 400

        /** Snelheden in de voorleesbalk. */
        val SNELHEDEN = listOf(0.75f, 1f, 1.25f, 1.5f, 2f)

        /** Korter dan dit is meestal geen echte zin ("art.", "a.", "1.") en gaat samen met de volgende. */
        private const val KORTSTE_ZIN = 40

        /**
         * Verdeelt de tekst van een pagina in zinnen (ook na ; en :), elk hoogstens [max] tekens.
         * Heel korte stukjes worden samengevoegd met de volgende zin.
         */
        fun zinnen(tekst: String, max: Int): List<String> {
            val schoon = maakSchoon(tekst)
            if (schoon.isEmpty()) return emptyList()
            val uit = mutableListOf<String>()
            val buffer = StringBuilder()
            for (deel in schoon.split(Regex("(?<=[.!?;:])\\s+"))) {
                if (buffer.isNotEmpty()) buffer.append(' ')
                buffer.append(deel)
                if (buffer.length >= KORTSTE_ZIN) { uit += knip(buffer.toString(), max); buffer.clear() }
            }
            if (buffer.isNotEmpty()) uit += knip(buffer.toString(), max)
            return uit
        }

        /** Afbrekingen herstellen en regeleinden binnen een zin (uit de PDF) vervangen door spaties. */
        private fun maakSchoon(tekst: String) =
            tekst.replace(Regex("-\\n(?=\\p{Ll})"), "").replace(Regex("\\s*\\n\\s*"), " ").trim()

        /**
         * Knipt lange tekst in stukken van hoogstens [max] tekens, bij voorkeur na een zin.
         * Regeleinden binnen een zin (uit de PDF) worden spaties, zodat de stem niet hapert.
         */
        fun knip(tekst: String, max: Int): List<String> {
            val schoon = maakSchoon(tekst)
            if (schoon.length <= max) return listOf(schoon)
            val uit = mutableListOf<String>()
            var rest = schoon
            while (rest.length > max) {
                val stuk = rest.take(max)
                val knip = maxOf(stuk.lastIndexOf(". "), stuk.lastIndexOf("? "), stuk.lastIndexOf("! "))
                    .takeIf { it > max / 3 }?.plus(1)
                    ?: stuk.lastIndexOf(' ').takeIf { it > 0 }
                    ?: max
                uit += rest.take(knip).trim()
                rest = rest.drop(knip).trim()
            }
            if (rest.isNotEmpty()) uit += rest
            return uit
        }
    }
}
