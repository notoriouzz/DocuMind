package nl.documind.app.ui.viewer

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import nl.documind.app.data.StemKeuze
import java.util.Locale

/** Een stem op de telefoon die zonder internet werkt. [kwaliteit] zoals Android hem opgeeft (100 zeer laag … 500 zeer goed). */
data class TelefoonStem(val keuze: StemKeuze, val programma: String, val land: String, val kwaliteit: Int)

/** De voorleesfunctie van Android, met elk geïnstalleerd voorleesprogramma. Reserve voor de [IngebouwdeStem], of zelf gekozen. */
class SysteemStem private constructor(private val tts: TextToSpeech) : Stem {

    /** Wat het voorleesprogramma terugmeldt; [woord] null = de zin is klaar. */
    private class Bericht(val nr: Int, val woord: Int?, val gelukt: Boolean = true)

    override suspend fun spreek(zinnen: Flow<Voorleeszin>, snelheid: Float, onWoord: (Voorleeszin, Int) -> Unit): Boolean = coroutineScope {
        val berichten = Channel<Bericht>(Channel.UNLIMITED)
        val onderweg = HashMap<Int, Voorleeszin>()
        // Steeds één zin vooruit klaarzetten, dan vallen er geen gaten
        val vrij = Semaphore(2)
        tts.setSpeechRate(snelheid)
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String) = stuur(id, -1)
            // Niet elk voorleesprogramma geeft door bij welk woord het is; anders blijft de hele zin gemarkeerd
            override fun onRangeStart(id: String, start: Int, end: Int, frame: Int) = stuur(id, start)
            override fun onDone(id: String) = stuur(id, null)
            @Deprecated("Verplicht voor oudere Android-versies")
            override fun onError(id: String) = stuur(id, null, false)
            override fun onError(id: String, errorCode: Int) = stuur(id, null, false)
            private fun stuur(id: String, plek: Int?, gelukt: Boolean = true) { berichten.trySend(Bericht(id.toInt(), plek, gelukt)) }
        })
        var aantal = 0
        var alles = false
        val vuller = launch {
            zinnen.collect { z ->
                vrij.acquire()
                val nr = aantal++
                onderweg[nr] = z
                if (tts.speak(z.gesproken.joinToString(" "), TextToSpeech.QUEUE_ADD, null, "$nr") != TextToSpeech.SUCCESS) berichten.trySend(Bericht(nr, null, false))
            }
            alles = true
            berichten.trySend(Bericht(-1, null, false))
        }
        var gesproken = false
        try {
            for (b in berichten) {
                val z = onderweg[b.nr]
                when {
                    z == null -> Unit
                    b.woord == null -> { onderweg.remove(b.nr); vrij.release(); if (b.gelukt) gesproken = true }
                    else -> onWoord(z, if (b.woord < 0) -1 else z.woordBij(b.woord))
                }
                if (alles && onderweg.isEmpty()) break
            }
            gesproken
        } finally {
            vuller.cancel()
            tts.stop()
        }
    }

    /** Welk woord er klinkt bij teken [plek] van de uitgesproken tekst. */
    private fun Voorleeszin.woordBij(plek: Int): Int = gesproken.runningFold(0) { som, w -> som + w.length + 1 }.drop(1).count { it <= plek }

    override fun sluit() { tts.shutdown() }

    companion object {
        /** De stem, of waarom het niet kan. */
        suspend fun maak(context: Context, taal: String): Pair<SysteemStem?, VoorleesStatus.Stand?> {
            // Geen enkel voorleesprogramma? Dan antwoordt Android nooit; vooraf controleren.
            val programma = voorkeursProgramma(context) ?: return null to VoorleesStatus.Stand.GEEN_PROGRAMMA
            val tts = open(context, programma) ?: return null to VoorleesStatus.Stand.GEEN_PROGRAMMA
            return bewaarAls(tts) {
                tts.setLanguage(Locale.forLanguageTag(if (taal == "nl") "nl-NL" else taal)) >= TextToSpeech.LANG_AVAILABLE && zonderInternet(context, tts, programma, taal)
            }.let { it to if (it == null) VoorleesStatus.Stand.GEEN_STEM else null }
        }

        /** Precies de gekozen stem; null = verwijderd, of hij wil voortaan internet. */
        suspend fun maak(context: Context, keuze: StemKeuze): SysteemStem? {
            val tts = open(context, keuze.programma) ?: return null
            return bewaarAls(tts) {
                tts.voices.orEmpty().firstOrNull { it.name == keuze.naam && it.bruikbaar }?.let { tts.setVoice(it) == TextToSpeech.SUCCESS } == true
            }
        }

        /** Alle stemmen van alle voorleesprogramma's die zonder internet werken, per taal; de beste eerst. */
        suspend fun alle(context: Context): Map<String, List<TelefoonStem>> = withContext(Dispatchers.IO) {
            programmas(context).flatMap { dienst ->
                val programma = dienst.serviceInfo.packageName
                val naam = dienst.loadLabel(context.packageManager).toString()
                val tts = open(context, programma) ?: return@flatMap emptyList()
                try {
                    // Een slecht programma mag de lijst van de andere niet tegenhouden
                    runCatching { tts.voices }.getOrNull().orEmpty().filter { it.bruikbaar }
                        .map { TelefoonStem(StemKeuze(taalcode(it.locale), programma, it.name), naam, it.locale.displayCountry, it.quality) }
                } finally {
                    tts.shutdown()
                }
            }.sortedWith(compareByDescending<TelefoonStem> { it.kwaliteit }.thenBy { it.land }.thenBy { it.keuze.naam }).groupBy { it.keuze.taal }
        }

        /** Sommige programma's geven een code van drie letters ("nld"); de app rekent met twee ("nl"). */
        internal fun taalcode(locale: Locale): String =
            if (locale.language.length == 2) locale.language else Locale.getISOLanguages().firstOrNull { Locale.of(it).isO3Language == locale.language } ?: locale.language

        /** Sommige stemmen sturen de tekst naar internet: niet met iemands documenten. */
        private val Voice.bruikbaar get() = !isNetworkConnectionRequired && TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in features.orEmpty()

        /** Opgestart voorleesprogramma; null als het er niet (meer) is. Android pakt dan stilletjes een ander, daarom eerst zelf kijken. */
        private suspend fun open(context: Context, programma: String): TextToSpeech? {
            if (programmas(context).none { it.serviceInfo.packageName == programma }) return null
            val opgestart = CompletableDeferred<Int>()
            val tts = TextToSpeech(context, { opgestart.complete(it) }, programma)
            var gelukt = false
            try {
                gelukt = withTimeoutOrNull(5_000) { opgestart.await() } == TextToSpeech.SUCCESS
            } finally {
                if (!gelukt) tts.shutdown()
            }
            return tts.takeIf { gelukt }
        }

        /** De stem als [klaar] lukt; anders het programma weer loslaten. */
        private inline fun bewaarAls(tts: TextToSpeech, klaar: () -> Boolean): SysteemStem? {
            val gelukt = runCatching(klaar).getOrDefault(false)
            if (!gelukt) tts.shutdown()
            return if (gelukt) SysteemStem(tts) else null
        }

        /** Wil de standaardstem internet, dan een andere in dezelfde taal. Zegt het programma niets over zijn stem, dan mag het zelf geen internet hebben. */
        private fun zonderInternet(context: Context, tts: TextToSpeech, programma: String, taal: String): Boolean {
            val huidig = tts.voice ?: return context.packageManager.checkPermission(Manifest.permission.INTERNET, programma) != PackageManager.PERMISSION_GRANTED
            if (!huidig.isNetworkConnectionRequired) return true
            val stem = tts.voices.orEmpty().firstOrNull { taalcode(it.locale) == taal && it.bruikbaar }
            return stem != null && tts.setVoice(stem) == TextToSpeech.SUCCESS
        }

        private fun programmas(context: Context) = context.packageManager.queryIntentServices(Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE), 0)

        /**
         * Het voorleesprogramma (TTS-dienst) dat we gebruiken: de standaard uit de Android-instellingen, anders het eerste
         * dat op de telefoon staat; null als er geen is. Zonder standaard kiest Android zelf alleen een systeemprogramma,
         * dus SherpaTTS op een telefoon zonder Google (LineageOS) zou dan nooit starten.
         */
        private fun voorkeursProgramma(context: Context): String? {
            val alle = programmas(context).map { it.serviceInfo.packageName }
            val standaard = Settings.Secure.getString(context.contentResolver, Settings.Secure.TTS_DEFAULT_SYNTH)
            return standaard?.takeIf { it in alle } ?: alle.firstOrNull()
        }
    }
}
