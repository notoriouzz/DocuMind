package nl.documind.app.ui.chat

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.toRoute
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.documind.app.DocuMindApp
import nl.documind.app.ai.ChatBericht
import nl.documind.app.ai.Gesprekregels
import nl.documind.app.ai.LlmEngine
import nl.documind.app.ai.ModelToestand
import nl.documind.app.data.ChatRepository
import nl.documind.app.data.DocumentRepository
import nl.documind.app.data.db.BerichtEntity
import nl.documind.app.data.db.GesprekEntity
import nl.documind.app.data.db.GesprekOverzicht
import nl.documind.app.navigation.Chat
import nl.documind.app.rag.Bron
import nl.documind.app.rag.Bronvraag
import nl.documind.app.rag.Fragment
import nl.documind.app.rag.Ophalen
import nl.documind.app.rag.Ophaler

/** Waar de antwoorden vandaan komen: één document, alle documenten of algemene kennis van het model. */
enum class Bereik { DOCUMENT, ALLE, ALGEMEEN }

/** Het antwoord dat nu geschreven wordt: tekst tot nu toe en de fragmenten die het model kreeg. */
data class LopendAntwoord(val tekst: String, val bronnen: List<Bron>, val zoekt: Boolean = false)

/**
 * Eén gesprek met de AI: berichten, het antwoord dat nu geschreven wordt, en stoppen.
 * Met "Mijn documenten" aan zoekt de app eerst de best passende stukken uit de documenten op (RAG)
 * en antwoordt het model alleen daarmee, met verwijzingen naar de pagina's.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(
    savedStateHandle: SavedStateHandle,
    private val chat: ChatRepository,
    private val llm: LlmEngine,
    private val ophaler: Ophaler,
    documenten: DocumentRepository,
) : ViewModel() {

    private val route = savedStateHandle.toRoute<Chat>()

    /** 0 = nog nieuw (het gesprek wordt pas gemaakt bij de eerste vraag). */
    private val gesprekId = MutableStateFlow(route.gesprekId)

    val berichten: StateFlow<List<BerichtEntity>> = gesprekId
        .flatMapLatest { id -> if (id == 0L) flowOf(emptyList()) else chat.volgBerichten(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val gesprek: StateFlow<GesprekEntity?> = gesprekId
        .flatMapLatest { id -> if (id == 0L) flowOf(null) else chat.volgGesprek(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Titels van de documenten, voor de bronknoppen. */
    val titels: StateFlow<Map<Long, String>> = documenten.volgDocumenten()
        .map { l -> l.associate { it.id to it.titel } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** Document waar het gesprek over gaat (vanuit de viewer of uit een bestaand gesprek); 0 = geen. */
    private val _documentId = MutableStateFlow(route.documentId)
    val documentId: StateFlow<Long> = _documentId.asStateFlow()

    /** Waar de antwoorden vandaan komen. Nieuw gesprek: vanuit de viewer dat document, anders alle documenten. */
    private val _bereik = MutableStateFlow(if (route.documentId != 0L) Bereik.DOCUMENT else Bereik.ALLE)
    val bereik: StateFlow<Bereik> = _bereik.asStateFlow()
    fun zetBereik(b: Bereik) { if (gesprekId.value == 0L) _bereik.value = b }

    val model: StateFlow<ModelToestand> = llm.toestand

    /** null = niet bezig. */
    private val _lopend = MutableStateFlow<LopendAntwoord?>(null)
    val lopend: StateFlow<LopendAntwoord?> = _lopend.asStateFlow()

    private val _fout = MutableStateFlow<String?>(null)
    val fout: StateFlow<String?> = _fout.asStateFlow()

    private var taak: Job? = null
    @Volatile private var gestopt = false

    init {
        // Bestaand gesprek: de keuze komt uit het gesprek zelf
        if (route.gesprekId != 0L) viewModelScope.launch {
            chat.gesprek(route.gesprekId)?.let { g ->
                _documentId.value = g.documentId ?: 0L
                _bereik.value = when {
                    !g.metDocumenten -> Bereik.ALGEMEEN
                    g.documentId != null -> Bereik.DOCUMENT
                    else -> Bereik.ALLE
                }
            }
        }
    }

    fun stuur(vraag: String) {
        val tekst = vraag.trim()
        if (tekst.isEmpty() || taak?.isActive == true) return
        _fout.value = null
        taak = viewModelScope.launch {
            val b = _bereik.value
            val opDocumenten = b != Bereik.ALGEMEEN
            val doc = _documentId.value.takeIf { b == Bereik.DOCUMENT && it != 0L }
            val id = gesprekId.value.takeIf { it != 0L }
                ?: chat.nieuwGesprek(tekst, metDocumenten = opDocumenten, documentId = doc).also { gesprekId.value = it }
            val vorige = chat.berichten(id)
            chat.voegToe(id, vanGebruiker = true, tekst = tekst)
            if (opDocumenten) beantwoordUitDocumenten(id, tekst, vorige) else beantwoordAlgemeen(id, tekst, vorige)
        }
    }

    private suspend fun beantwoordAlgemeen(id: Long, tekst: String, vorige: List<BerichtEntity>) {
        val eerder = Gesprekregels.inkorten(vorige.map { ChatBericht(it.vanGebruiker, zichtbaar(it)) })
        schrijf(id, tekst, Gesprekregels.SYSTEEM, eerder, emptyList())
    }

    private suspend fun beantwoordUitDocumenten(id: Long, tekst: String, vorige: List<BerichtEntity>) {
        _lopend.value = LopendAntwoord("", emptyList(), zoekt = true)
        // Korte vervolgvraag ("en artikel 5?")? Dan ook met de vorige vraag zoeken
        val vorigeVraag = vorige.lastOrNull { it.vanGebruiker }?.tekst
        val zoekvraag = if (Ophalen.termen(tekst).size < 3 && vorigeVraag != null) "$vorigeVraag $tekst" else tekst
        val fragmenten: List<Fragment> = ophaler.fragmenten(zoekvraag, _documentId.value.takeIf { _bereik.value == Bereik.DOCUMENT && it != 0L })
        if (fragmenten.isEmpty()) {
            chat.voegToe(id, vanGebruiker = false, tekst = NIETS_GEVONDEN)
            _lopend.value = null
            return
        }
        // Alleen het laatste stukje van het gesprek gaat mee: de fragmenten nemen de meeste ruimte in
        val eerder = Gesprekregels.inkorten(vorige.map { ChatBericht(it.vanGebruiker, zichtbaar(it)) }, maxTekens = 1500)
        schrijf(id, Bronvraag.bericht(tekst, fragmenten), Bronvraag.SYSTEEM, eerder, fragmenten, Bronvraag.TEMPERATUUR)
    }

    /** Laat het model schrijven en bewaart het antwoord (ook als het gestopt wordt). */
    private suspend fun schrijf(id: Long, bericht: String, systeem: String, eerder: List<ChatBericht>, fragmenten: List<Fragment>, temperatuur: Double = 0.6) {
        val bronnen = fragmenten.map { Bron(it.documentId, it.paginaVan, it.paginaTot) }
        val antwoord = StringBuilder()
        _lopend.value = LopendAntwoord("", bronnen)
        try {
            llm.antwoord(bericht, systeem = systeem, eerder = eerder, temperatuur = temperatuur).collect { stukje ->
                antwoord.append(stukje)
                _lopend.value = LopendAntwoord(antwoord.toString(), bronnen)
            }
        } catch (e: Exception) {
            if (e !is kotlinx.coroutines.CancellationException) _fout.value = e.message ?: e.javaClass.simpleName
        } finally {
            withContext(NonCancellable) {
                val klaar = antwoord.toString().trim()
                if (klaar.isNotEmpty()) chat.voegToe(id, vanGebruiker = false, tekst = klaar + if (gestopt) GESTOPT else "", bronnen = Bronvraag.bewaar(fragmenten))
                _lopend.value = null
                gestopt = false
            }
        }
    }

    fun stop() {
        if (taak?.isActive != true) return
        gestopt = true
        llm.stop()
        taak?.cancel()
    }

    companion object {
        const val GESTOPT = " …(gestopt)"
        const val NIETS_GEVONDEN = "Ik heb hierover niets gevonden in je documenten. Probeer andere woorden, " +
            "of begin een algemeen gesprek (zonder documenten)."

        /** Tekst zoals de gebruiker hem ziet: [1] → (p. 12). */
        fun zichtbaar(b: BerichtEntity): String =
            if (b.bronnen.isEmpty()) b.tekst else Bronvraag.metPaginas(b.tekst, Bronvraag.lees(b.bronnen))

        val Factory = viewModelFactory {
            initializer {
                val c = (this[APPLICATION_KEY] as DocuMindApp).container
                ChatViewModel(createSavedStateHandle(), c.chatRepository, c.llmEngine, c.ophaler, c.documentRepository)
            }
        }
    }
}

/** Lijst met gesprekken. */
class ChatLijstViewModel(private val chat: ChatRepository, llm: LlmEngine) : ViewModel() {
    val gesprekken: StateFlow<List<GesprekOverzicht>?> = chat.volgGesprekken()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val model: StateFlow<ModelToestand> = llm.toestand

    fun verwijder(id: Long) { viewModelScope.launch { chat.verwijder(id) } }
    fun hernoem(id: Long, titel: String) { viewModelScope.launch { chat.hernoem(id, titel) } }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val c = (this[APPLICATION_KEY] as DocuMindApp).container
                ChatLijstViewModel(c.chatRepository, c.llmEngine)
            }
        }
    }
}
