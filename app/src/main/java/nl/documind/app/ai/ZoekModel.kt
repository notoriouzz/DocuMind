package nl.documind.app.ai

import android.content.Context
import android.util.Log
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.EmbeddingEngine
import com.google.ai.edge.litertlm.EmbeddingEngineConfig
import com.google.ai.edge.litertlm.EmbeddingOptions
import com.google.ai.edge.litertlm.InputData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Klein zoekmodel (EmbeddingGemma 2 Text 270M, 165 MB) via LiteRT-LM: zet tekst om in een vector die de betekenis vastlegt,
 * zodat de AI ook stukken vindt met andere woorden ("toestemming" ↔ "vergunning"). Optioneel: zonder model zoekt de app op woorden.
 */
class ZoekModel(private val context: Context, val opslag: ModelOpslag) {

    val beschikbaar: Boolean get() = opslag.bestand != null

    private val slot = Mutex()
    private var engine: EmbeddingEngine? = null
    private var mislukt = false
    private val planner = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var uitlaadTaak: Job? = null

    /** Vectoren voor [teksten] (zelfde volgorde), of null als het model er niet is of niet laadt. */
    suspend fun vectoren(teksten: List<String>): List<FloatArray>? = slot.withLock {
        uitlaadTaak?.cancel()
        val e = laad() ?: return@withLock null
        try {
            withContext(Dispatchers.Default) {
                e.computeEmbeddingBatch(teksten.map { listOf(InputData.Text(it.take(MAX_TEKENS))) }, OPTIES).map { it.embedding }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Vectoren berekenen mislukt", t)
            null
        } finally {
            planUitladen()
        }
    }

    suspend fun vraagVector(vraag: String): FloatArray? = vectoren(listOf(vraagTekst(vraag)))?.firstOrNull()

    /** Nieuw of verwijderd model: oude engine weg, opnieuw proberen te laden. */
    suspend fun modelGewijzigd() = slot.withLock { sluit(); mislukt = false }

    /** Telefoon vraagt geheugen: uitladen als het model niets doet. */
    fun geheugenNodig() { if (!slot.isLocked) planner.launch { slot.withLock { sluit() } } }

    private suspend fun laad(): EmbeddingEngine? {
        engine?.let { return it }
        if (mislukt) return null
        val bestand = opslag.bestand ?: return null
        return withContext(Dispatchers.Default) {
            val start = System.currentTimeMillis()
            for ((naam, backend) in listOf("GPU" to Backend.GPU(), "CPU" to Backend.CPU())) {
                val e = EmbeddingEngine(
                    EmbeddingEngineConfig(modelPath = bestand.absolutePath, backend = backend, cacheDir = context.cacheDir.path, maxInputLength = MAX_TOKENS)
                )
                try {
                    e.initialize()
                    engine = e
                    Log.i(TAG, "Zoekmodel geladen op $naam in ${System.currentTimeMillis() - start} ms")
                    return@withContext e
                } catch (t: Throwable) {
                    Log.w(TAG, "Zoekmodel laden op $naam mislukt", t)
                    runCatching { e.close() }
                }
            }
            mislukt = true // niet bij elke vraag opnieuw proberen; na een nieuw model wel (modelGewijzigd)
            null
        }
    }

    private fun sluit() {
        engine?.let { runCatching { it.close() } }
        engine = null
    }

    private fun planUitladen() {
        uitlaadTaak?.cancel()
        uitlaadTaak = planner.launch {
            delay(UITLADEN_NA_MS)
            slot.withLock { sluit() }
            Log.i(TAG, "Zoekmodel uit het geheugen gehaald (niet gebruikt)")
        }
    }

    companion object {
        private const val TAG = "DocuMindRAG"
        const val NAAM = "zoekmodel.litertlm"
        /** 256 getallen per stuk (het model kan 128–768; 256 is ± 1 KB per stuk en vrijwel even goed). */
        const val DIMENSIE = 256
        /** Een stuk is ± 400 woorden ≈ 700 tokens, maar soms ruim 1024; het model kiest zelf de kleinste passende maat. */
        private const val MAX_TOKENS = 2048
        /** Veiligheidsgrens (± 4 tekens per token) zodat een tekst nooit boven [MAX_TOKENS] uitkomt. */
        private const val MAX_TEKENS = 6000
        private const val UITLADEN_NA_MS = 2 * 60_000L
        private val OPTIES = EmbeddingOptions(normalize = true, outputSize = DIMENSIE)

        /** Opmaak die het model verwacht (modelkaart EmbeddingGemma 2, "Question answering"). */
        fun vraagTekst(vraag: String) = "task: question answering | query: ${vraag.trim()}"
        fun stukTekst(kop: String, tekst: String) = "title: ${kop.ifBlank { "none" }} | text: ${tekst.trim()}"
    }
}
