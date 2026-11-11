package nl.documind.app.ai

import android.content.Context
import android.util.Log
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.SamplerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Taalmodel op de telefoon zelf via LiteRT-LM (Google, Apache-2.0). Er gaat niets naar internet.
 * Het model wordt pas geladen bij het eerste gebruik; eerst op de GPU, lukt dat niet dan op de CPU.
 */
class LiteRtLmEngine(private val context: Context, private val opslag: ModelOpslag) : LlmEngine {

    private val _toestand = MutableStateFlow(beginToestand())
    override val toestand: StateFlow<ModelToestand> = _toestand.asStateFlow()

    override val redenNietBeschikbaar: String =
        "Er is nog geen AI-model geïmporteerd. Importeer een model via Instellingen."

    private val slot = Mutex()
    private var engine: Engine? = null
    @Volatile private var lopend: Conversation? = null

    private fun beginToestand() = ModelToestand(if (opslag.bestand != null) ModelStand.NIET_GELADEN else ModelStand.GEEN_MODEL)

    override suspend fun laad(): Boolean = slot.withLock {
        if (engine != null) return@withLock true
        val bestand = opslag.bestand ?: run { _toestand.value = ModelToestand(ModelStand.GEEN_MODEL); return@withLock false }
        _toestand.value = ModelToestand(ModelStand.LADEN)
        withContext(Dispatchers.Default) {
            val start = System.currentTimeMillis()
            var laatsteFout: Throwable? = null
            for ((naam, backend) in listOf("GPU" to Backend.GPU(), "CPU" to Backend.CPU())) {
                val e = Engine(
                    EngineConfig(
                        modelPath = bestand.absolutePath,
                        backend = backend,
                        maxNumTokens = MAX_TOKENS,
                        cacheDir = context.cacheDir.path,
                    )
                )
                try {
                    e.initialize()
                    engine = e
                    _toestand.value = ModelToestand(ModelStand.KLAAR, rekenaar = naam, laadtijdMs = System.currentTimeMillis() - start)
                    Log.i(TAG, "Model geladen op $naam in ${System.currentTimeMillis() - start} ms")
                    return@withContext true
                } catch (t: Throwable) {
                    Log.w(TAG, "Laden op $naam mislukt", t)
                    laatsteFout = t
                    runCatching { e.close() }
                }
            }
            _toestand.value = ModelToestand(ModelStand.FOUT, fout = laatsteFout?.message ?: "Onbekende fout")
            false
        }
    }

    override suspend fun ontlaad() = slot.withLock {
        stop()
        engine?.let { e -> withContext(Dispatchers.Default) { runCatching { e.close() } } }
        engine = null
        _toestand.value = beginToestand()
    }

    override fun antwoord(vraag: String, systeem: String?, eerder: List<ChatBericht>): Flow<String> = flow {
        if (!laad()) throw IllegalStateException(_toestand.value.fout ?: redenNietBeschikbaar)
        val e = engine ?: throw IllegalStateException(redenNietBeschikbaar)
        val gesprek = e.createConversation(
            ConversationConfig(
                systemInstruction = systeem?.let { Contents.of(it) },
                initialMessages = eerder.map { if (it.vanGebruiker) Message.user(it.tekst) else Message.model(it.tekst) },
                samplerConfig = SamplerConfig(topK = 40, topP = 0.95, temperature = 0.6),
            )
        )
        lopend = gesprek
        try {
            gesprek.sendMessageAsync(vraag).collect { emit(it.toString()) }
        } finally {
            // Afgebroken (stopknop, scherm dicht)? Dan eerst het rekenen stoppen, daarna opruimen
            runCatching { gesprek.cancelProcess() }
            lopend = null
            runCatching { gesprek.close() }
        }
    }.flowOn(Dispatchers.Default)

    override fun stop() {
        lopend?.let { runCatching { it.cancelProcess() } }
    }

    override suspend fun modelGewijzigd() {
        ontlaad()
    }

    companion object {
        private const val TAG = "DocuMindAI"
        /** Hoeveel tekst (vraag + fragmenten + antwoord) het model tegelijk kan overzien, in tokens. */
        const val MAX_TOKENS = 8192
    }
}
