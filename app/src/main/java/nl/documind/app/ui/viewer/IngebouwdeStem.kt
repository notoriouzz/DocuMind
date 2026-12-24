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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.documind.app.ai.Taal
import java.io.File
import kotlin.math.abs

/**
 * Ingebouwde stemmen (5.8): Piper-stemmen "alex" (Nederlands, CC0) en "kristin" (Engels, publiek domein) via sherpa-onnx (Apache-2.0), helemaal in de app.
 * Maakt zin voor zin audio en speelt die af; terwijl een zin klinkt, wordt de volgende al gemaakt (geen gaten).
 */
class IngebouwdeStem private constructor(private val tts: OfflineTts) : Stem {

    override suspend fun spreek(zinnen: Flow<Voorleeszin>, snelheid: Float, onWoord: (Voorleeszin, Int) -> Unit): Boolean = coroutineScope {
        val rate = tts.sampleRate()
        val klaar = Channel<Triple<Voorleeszin, FloatArray, List<Int>>>(capacity = 1)
        val maker = launch(Dispatchers.Default) {
            zinnen.collect { zin ->
                ensureActive()
                // generate() is niet tegelijk aan te roepen (nieuwe pagina terwijl de oude nog rekent): één tegelijk
                val samples = synchronized(tts) { tts.generate(zin.gesproken.joinToString(" "), 0, snelheid).samples }
                klaar.send(Triple(zin, samples, woordBegin(zin.gesproken, samples, rate)))
            }
            klaar.close()
        }
        val track = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_FLOAT).setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        var frames = 0L
        /** Alles wat klaarstaat om te klinken: vanaf welk frame welk woord. */
        val rij = ArrayDeque<Triple<Long, Voorleeszin, Int>>()
        // Meekijken waar het geluid echt is: er staat altijd wat klaar in de buffer. Zelfde thread als het vullen van de rij.
        val volger = launch {
            while (true) {
                val nu = track.playbackHeadPosition.toLong() and 0xffffffffL
                var woord: Triple<Long, Voorleeszin, Int>? = null
                while (rij.firstOrNull()?.let { it.first <= nu } == true) woord = rij.removeFirst()
                woord?.let { onWoord(it.second, it.third) }
                delay(30)
            }
        }
        try {
            track.play()
            var gesproken = false
            var stil = 0
            for ((zin, samples, begin) in klaar) {
                if (samples.isNotEmpty()) gesproken = true
                // Stem kapot: niet stilletjes door het hele document vliegen
                if (!gesproken && ++stil == STIL_MAX) return@coroutineScope false
                begin.forEachIndexed { w, b -> rij += Triple(frames + b, zin, w) }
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
            true
        } finally {
            maker.cancel()
            volger.cancel()
            runCatching { track.pause(); track.flush() }
            track.release()
        }
    }

    override fun sluit() { runCatching { synchronized(tts) { tts.release() } } }

    companion object {
        private const val TAG = "DocuMindStem"
        private const val ASSETS = "stem"
        /** Ophogen bij een andere stem: dan wordt hij opnieuw uit de app gekopieerd. */
        private const val VERSIE = "alex-kristin-medium-int8-1"

        /**
         * Bij welk sample elk van de [woorden] ongeveer begint. De stem geeft geen tijden per woord, dus dit is een
         * schatting: de tijd verdeeld naar de lengte van de woorden, met de hoorbare pauzes na een leesteken als houvast.
         * Gemeten op de telefoon (12-2026): gemiddeld ± 0,1 s ernaast.
         */
        fun woordBegin(woorden: List<String>, samples: FloatArray, rate: Int): List<Int> {
            if (samples.isEmpty()) return emptyList()
            val geluid = samples.indices.filter { abs(samples[it]) > STIL }.ifEmpty { listOf(0, samples.size) }
            val leestekens = woorden.dropLast(1).indices.filter { woorden[it].last() in ",;:.!?" }
            // De langste stiltes horen bij de leestekens; zijn er minder pauzes dan leestekens, dan geen houvast
            val pauzes = geluid.zipWithNext().filter { (a, b) -> b - a > rate / 10 }.sortedByDescending { (a, b) -> b - a }.take(leestekens.size).sortedBy { it.first }
            val knippen = if (pauzes.size == leestekens.size) leestekens else emptyList()
            val grenzen = if (knippen.isEmpty()) emptyList() else pauzes
            return (0..knippen.size).flatMap { d ->
                val deel = woorden.subList(if (d == 0) 0 else knippen[d - 1] + 1, knippen.getOrNull(d)?.plus(1) ?: woorden.size)
                val van = if (d == 0) geluid.first() else grenzen[d - 1].second
                val tot = grenzen.getOrNull(d)?.first ?: geluid.last()
                val gewichten = deel.map(::gewicht)
                gewichten.runningFold(0f, Float::plus).dropLast(1).map { (van + (tot - van) * (it / gewichten.sum())).toInt() }
            }
        }

        /** Hoelang een woord ongeveer duurt. Cijfers worden woorden ("417" = "vierhonderdzeventien"). */
        private fun gewicht(woord: String): Float {
            val cijfers = woord.count { it.isDigit() }
            return 1f + woord.count { it.isLetter() } + cijfers * (if (cijfers > 2) 6 else 4)
        }

        /** Alleen de stem zelf verschilt; de klanken (tokens.txt) en uitspraakregels (espeak-ng-data) zijn voor beide gelijk. */
        private val STEMMEN = mapOf(Taal.NEDERLANDS to "stem.onnx", Taal.ENGELS to "stem-en.onnx")

        private const val STIL = 0.02f
        private const val STIL_MAX = 5

        /**
         * Laadt de stem, of null als hij niet in de app zit (verse kloon zonder `scripts\haal-stem.ps1`) of niet laadt;
         * dan gebruikt de [Voorlezer] de voorleesfunctie van Android. Eerste keer: ± 40 MB uit de app naar de opslag kopiëren.
         */
        suspend fun maak(context: Context, taal: String = Taal.NEDERLANDS): IngebouwdeStem? = withContext(Dispatchers.IO) {
            try {
                val stem = STEMMEN[taal] ?: return@withContext null
                if (stem !in context.assets.list(ASSETS).orEmpty()) return@withContext null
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
                            model = File(map, stem).path,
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
