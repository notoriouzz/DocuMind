package nl.documind.app.ai

import android.content.Context
import android.util.Log
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.ResponseFormat
import com.google.ai.edge.litertlm.SamplerConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
    /** Het model geeft één antwoord tegelijk; een volgende vraag wacht hier op zijn beurt. */
    private val beurt = Mutex()
    private var engine: Engine? = null
    /** Is het deel voor beeld en geluid ook geladen? */
    private var metZintuigen = false
    @Volatile private var lopend: Conversation? = null
    /** Model wordt uitgeladen terwijl het nog schrijft: het halve antwoord telt dan niet als af. */
    @Volatile private var afgebroken = false

    /** Haalt het model na [UITLADEN_NA_MS] zonder gebruik uit het geheugen (± 2 GB vrij voor de rest van de telefoon). */
    private val planner = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var uitlaadTaak: Job? = null

    private fun planUitladen() {
        uitlaadTaak?.cancel()
        uitlaadTaak = planner.launch {
            delay(UITLADEN_NA_MS)
            Log.i(TAG, "Model uit het geheugen gehaald (niet gebruikt)")
            ontlaad()
        }
    }

    /** De telefoon heeft geheugen nodig en de app staat op de achtergrond: model meteen uitladen (als het niets doet). */
    fun geheugenNodig() {
        if (lopend != null || engine == null) return
        uitlaadTaak?.cancel()
        planner.launch { Log.i(TAG, "Model uitgeladen: telefoon vraagt geheugen"); ontlaad() }
    }

    private fun beginToestand() = ModelToestand(if (opslag.bestand != null) ModelStand.NIET_GELADEN else ModelStand.GEEN_MODEL)

    override suspend fun laad(): Boolean = laad(zintuigen = false)

    private suspend fun laad(zintuigen: Boolean): Boolean = slot.withLock {
        uitlaadTaak?.cancel()
        engine?.let { e ->
            if (metZintuigen || !zintuigen) return@withLock true
            // Opnieuw laden, nu met beeld en geluid erbij
            withContext(Dispatchers.Default) { runCatching { e.close() } }
            engine = null
        }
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
                        visionBackend = if (zintuigen) backend else null,
                        audioBackend = if (zintuigen) Backend.CPU() else null,
                        maxNumTokens = MAX_TOKENS,
                        cacheDir = context.cacheDir.path,
                    )
                )
                try {
                    e.initialize()
                    engine = e
                    metZintuigen = zintuigen
                    _toestand.value = ModelToestand(ModelStand.KLAAR, rekenaar = naam, laadtijdMs = System.currentTimeMillis() - start)
                    Log.i(TAG, "Model geladen op $naam${if (zintuigen) " met beeld en geluid" else ""} in ${System.currentTimeMillis() - start} ms")
                    planUitladen()
                    return@withContext true
                } catch (t: Throwable) {
                    Log.w(TAG, "Laden op $naam mislukt", t)
                    laatsteFout = t
                    runCatching { e.close() }
                }
            }
            _toestand.value = ModelToestand(ModelStand.FOUT, fout = foutmelding(laatsteFout))
            false
        }
    }

    override suspend fun ontlaad() {
        lopend?.let { afgebroken = true; runCatching { it.cancelProcess() } }
        beurt.withLock {
            slot.withLock {
                engine?.let { e -> withContext(Dispatchers.Default) { runCatching { e.close() } } }
                engine = null
                _toestand.value = beginToestand()
            }
        }
    }

    override fun antwoord(vraag: String, systeem: String?, eerder: List<ChatBericht>, temperatuur: Double, patroon: String?, beeld: ByteArray?, geluid: ByteArray?): Flow<String> = flow { beurt.withLock {
        if (!laad(zintuigen = beeld != null || geluid != null)) throw IllegalStateException(_toestand.value.fout ?: redenNietBeschikbaar)
        val e = engine ?: throw IllegalStateException(redenNietBeschikbaar)
        val gesprek = e.createConversation(
            ConversationConfig(
                systemInstruction = systeem?.let { Contents.of(it) },
                initialMessages = eerder.map { if (it.vanGebruiker) Message.user(it.tekst) else Message.model(it.tekst) },
                samplerConfig = SamplerConfig(topK = 40, topP = 0.95, temperature = temperatuur),
                // Nooit eindeloos doorschrijven (bij herhaling): hoogstens ± 500 woorden
                maxOutputToken = MAX_ANTWOORD,
                enableResponseFormat = patroon != null,
            )
        )
        afgebroken = false
        lopend = gesprek
        uitlaadTaak?.cancel()
        try {
            // Volgorde zoals in de voorbeelden van Google: de afbeelding vóór de vraag, het geluid na de opdracht
            val inhoud = listOfNotNull(beeld?.let { Content.ImageBytes(it) }, Content.Text(vraag), geluid?.let { Content.AudioBytes(it) })
            gesprek.sendMessageAsync(Contents.of(inhoud), responseFormat = patroon?.let { ResponseFormat.regex(it) }).collect { emit(it.toString()) }
            if (afgebroken) throw IllegalStateException("Het model is tussendoor uit het geheugen gehaald.")
        } finally {
            // Afgebroken (stopknop, scherm dicht)? Dan eerst het rekenen stoppen, daarna opruimen
            runCatching { gesprek.cancelProcess() }
            lopend = null
            runCatching { gesprek.close() }
            planUitladen()
        }
    } }.flowOn(Dispatchers.Default)

    override suspend fun modelGewijzigd() {
        ontlaad()
    }

    /** Begrijpelijke uitleg bij een laadfout, met de technische melding erachter. */
    private fun foutmelding(t: Throwable?): String {
        val technisch = t?.message?.take(120) ?: t?.javaClass?.simpleName ?: "onbekend"
        val info = android.app.ActivityManager.MemoryInfo()
        context.getSystemService(android.app.ActivityManager::class.java)?.getMemoryInfo(info)
        val vrijMb = info.availMem / (1024 * 1024)
        return if (t is OutOfMemoryError || vrijMb < 1500)
            "Te weinig werkgeheugen vrij ($vrijMb MB). Sluit andere apps en probeer het opnieuw. ($technisch)"
        else "Het model kon niet geladen worden. Probeer het opnieuw of importeer het model opnieuw. ($technisch)"
    }

    companion object {
        private const val TAG = "DocuMindAI"
        /** Na 5 minuten zonder vragen gaat het model uit het geheugen; opnieuw laden duurt ± 5 s. */
        const val UITLADEN_NA_MS = 5 * 60_000L
        /** Hoeveel tekst (vraag + fragmenten + antwoord) het model tegelijk kan overzien, in tokens. */
        const val MAX_TOKENS = 8192
        /** Langste antwoord in tokens (± 500 woorden). */
        const val MAX_ANTWOORD = 768
    }
}
