package nl.documind.app.ui.viewer

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Ingebouwde Nederlandse stem (5.8): Piper-stem "alex" (CC0) via sherpa-onnx (Apache-2.0), helemaal in de app.
 * Maakt zin voor zin audio en speelt die af; terwijl een zin klinkt, wordt de volgende al gemaakt (geen gaten).
 */
class IngebouwdeStem private constructor(private val tts: OfflineTts) {

    /**
     * Spreekt [zinnen] achter elkaar uit op [snelheid] (1 = normaal). [onZin] krijgt het nummer van de zin die begint.
     * Keert terug als alles gespeeld is, met het aantal zinnen dat echt geluid gaf; annuleren (pauze, stop) breekt meteen af.
     */
    suspend fun spreek(zinnen: List<String>, snelheid: Float, onZin: (Int) -> Unit): Int = coroutineScope {
        val klaar = Channel<Pair<Int, FloatArray>>(capacity = 1)
        val maker = launch(Dispatchers.Default) {
            for ((i, zin) in zinnen.withIndex()) {
                ensureActive()
                // generate() is niet tegelijk aan te roepen (nieuwe pagina terwijl de oude nog rekent): één tegelijk
                val samples = synchronized(tts) { tts.generate(zin, 0, snelheid).samples }
                klaar.send(i to samples)
            }
            klaar.close()
        }
        val rate = tts.sampleRate()
        val track = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_FLOAT).setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        try {
            track.play()
            var frames = 0L
            var gesproken = 0
            for ((i, samples) in klaar) {
                if (samples.isNotEmpty()) gesproken++
                onZin(i)
                withContext(Dispatchers.IO) {
                    // In stukjes van 0,1 s schrijven, zodat pauzeren meteen werkt
                    var vanaf = 0
                    while (vanaf < samples.size) {
                        ensureActive()
                        val n = minOf(rate / 10, samples.size - vanaf)
                        val geschreven = track.write(samples, vanaf, n, AudioTrack.WRITE_BLOCKING)
                        if (geschreven <= 0) break
                        vanaf += geschreven
                    }
                }
                frames += samples.size
            }
            // Wachten tot de laatste zin echt klaar is met klinken
            while (track.playbackHeadPosition.toLong() and 0xffffffffL < frames) delay(50)
            gesproken
        } finally {
            maker.cancel()
            runCatching { track.pause(); track.flush() }
            track.release()
        }
    }

    fun sluit() = runCatching { synchronized(tts) { tts.release() } }

    companion object {
        private const val TAG = "DocuMindStem"
        private const val ASSETS = "stem"
        /** Ophogen bij een andere stem: dan wordt hij opnieuw uit de app gekopieerd. */
        private const val VERSIE = "alex-medium-int8-1"

        /**
         * Laadt de stem, of null als hij niet in de app zit (verse kloon zonder `scripts\haal-stem.ps1`) of niet laadt;
         * dan gebruikt de [Voorlezer] de voorleesfunctie van Android. Eerste keer: ± 37 MB uit de app naar de opslag kopiëren.
         */
        suspend fun maak(context: Context): IngebouwdeStem? = withContext(Dispatchers.IO) {
            try {
                if (context.assets.list(ASSETS).isNullOrEmpty()) return@withContext null
                val map = File(context.noBackupFilesDir, ASSETS)
                val merk = File(map, "versie")
                if (!merk.isFile || merk.readText() != VERSIE) {
                    map.deleteRecursively()
                    kopieer(context, ASSETS, map)
                    merk.writeText(VERSIE)
                }
                val start = System.currentTimeMillis()
                val config = OfflineTtsConfig(
                    model = OfflineTtsModelConfig(
                        vits = OfflineTtsVitsModelConfig(
                            model = File(map, "stem.onnx").path,
                            tokens = File(map, "tokens.txt").path,
                            dataDir = File(map, "espeak-ng-data").path,
                        ),
                        numThreads = 2,
                        provider = "cpu",
                    ),
                )
                IngebouwdeStem(OfflineTts(null, config)).also { Log.i(TAG, "Stem geladen in ${System.currentTimeMillis() - start} ms") }
            } catch (t: Throwable) {
                Log.w(TAG, "Ingebouwde stem niet beschikbaar", t)
                null
            }
        }

        /** Map uit de app (assets) naar [doel] kopiëren, met submappen. */
        private fun kopieer(context: Context, pad: String, doel: File) {
            val kinderen = context.assets.list(pad).orEmpty()
            if (kinderen.isEmpty()) {
                doel.parentFile?.mkdirs()
                context.assets.open(pad).use { invoer -> doel.outputStream().use { invoer.copyTo(it) } }
                return
            }
            doel.mkdirs()
            kinderen.forEach { kopieer(context, "$pad/$it", File(doel, it)) }
        }
    }
}
