package nl.documind.app.ui.viewer

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

/** De voorleesfunctie van Android, met elk geïnstalleerd voorleesprogramma. Reserve voor de [IngebouwdeStem]. */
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
            val opgestart = CompletableDeferred<Int>()
            val tts = TextToSpeech(context, { opgestart.complete(it) }, programma)
            val probleem = when {
                withTimeoutOrNull(5_000) { opgestart.await() } != TextToSpeech.SUCCESS || tts.engines.isEmpty() -> VoorleesStatus.Stand.GEEN_PROGRAMMA
                tts.setLanguage(Locale.forLanguageTag(if (taal == "nl") "nl-NL" else taal)) < TextToSpeech.LANG_AVAILABLE -> VoorleesStatus.Stand.GEEN_STEM
                !zonderInternet(tts, taal) -> VoorleesStatus.Stand.GEEN_STEM
                else -> return SysteemStem(tts) to null
            }
            tts.shutdown()
            return null to probleem
        }

        /** Sommige stemmen sturen de tekst naar internet: niet met iemands documenten. Kiest dan een andere stem in dezelfde taal. */
        private fun zonderInternet(tts: TextToSpeech, taal: String): Boolean {
            if (tts.voice?.isNetworkConnectionRequired != true) return true
            val stem = tts.voices.orEmpty().firstOrNull { it.locale.language == taal && !it.isNetworkConnectionRequired && TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features }
            return stem != null && tts.setVoice(stem) == TextToSpeech.SUCCESS
        }

        /**
         * Het voorleesprogramma (TTS-dienst) dat we gebruiken: de standaard uit de Android-instellingen, anders het eerste
         * dat op de telefoon staat; null als er geen is. Zonder standaard kiest Android zelf alleen een systeemprogramma,
         * dus SherpaTTS op een telefoon zonder Google (LineageOS) zou dan nooit starten.
         */
        private fun voorkeursProgramma(context: Context): String? {
            val alle = context.packageManager
                .queryIntentServices(Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE), 0)
                .map { it.serviceInfo.packageName }
            val standaard = Settings.Secure.getString(context.contentResolver, Settings.Secure.TTS_DEFAULT_SYNTH)
            return standaard?.takeIf { it in alle } ?: alle.firstOrNull()
        }
    }
}
