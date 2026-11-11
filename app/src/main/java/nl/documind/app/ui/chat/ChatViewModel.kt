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
import nl.documind.app.ai.Gesprekregels
import nl.documind.app.ai.LlmEngine
import nl.documind.app.ai.ModelToestand
import nl.documind.app.data.ChatRepository
import nl.documind.app.data.db.BerichtEntity
import nl.documind.app.data.db.GesprekOverzicht
import nl.documind.app.navigation.Chat

/** Eén gesprek met de AI: berichten, het antwoord dat nu geschreven wordt, en stoppen. */
@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(savedStateHandle: SavedStateHandle, private val chat: ChatRepository, private val llm: LlmEngine) : ViewModel() {

    /** 0 = nog nieuw (het gesprek wordt pas gemaakt bij de eerste vraag). */
    private val gesprekId = MutableStateFlow(savedStateHandle.toRoute<Chat>().gesprekId)

    val berichten: StateFlow<List<BerichtEntity>> = gesprekId
        .flatMapLatest { id -> if (id == 0L) flowOf(emptyList()) else chat.volgBerichten(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val titel: StateFlow<String?> = gesprekId
        .flatMapLatest { id -> if (id == 0L) flowOf(null) else chat.volgGesprek(id).map { it?.titel } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val model: StateFlow<ModelToestand> = llm.toestand

    /** Het antwoord dat nu geschreven wordt (null = niet bezig). Leeg = nog geen woord (model denkt na of laadt). */
    private val _lopend = MutableStateFlow<String?>(null)
    val lopend: StateFlow<String?> = _lopend.asStateFlow()

    private val _fout = MutableStateFlow<String?>(null)
    val fout: StateFlow<String?> = _fout.asStateFlow()

    private var taak: Job? = null

    fun stuur(vraag: String) {
        val tekst = vraag.trim()
        if (tekst.isEmpty() || taak?.isActive == true) return
        _fout.value = null
        taak = viewModelScope.launch {
            val id = gesprekId.value.takeIf { it != 0L } ?: chat.nieuwGesprek(tekst).also { gesprekId.value = it }
            val eerder = Gesprekregels.inkorten(chat.geschiedenis(id))
            chat.voegToe(id, vanGebruiker = true, tekst = tekst)
            val antwoord = StringBuilder()
            _lopend.value = ""
            try {
                llm.antwoord(tekst, systeem = Gesprekregels.SYSTEEM, eerder = eerder).collect { stukje ->
                    antwoord.append(stukje)
                    _lopend.value = antwoord.toString()
                }
            } catch (e: Exception) {
                if (e !is kotlinx.coroutines.CancellationException) _fout.value = e.message ?: e.javaClass.simpleName
            } finally {
                // Ook een afgebroken antwoord bewaren (met een teken dat het gestopt is)
                withContext(NonCancellable) {
                    val klaar = antwoord.toString().trim()
                    if (klaar.isNotEmpty()) chat.voegToe(id, vanGebruiker = false, tekst = klaar + if (gestopt) GESTOPT else "")
                    _lopend.value = null
                    gestopt = false
                }
            }
        }
    }

    @Volatile private var gestopt = false

    fun stop() {
        if (taak?.isActive != true) return
        gestopt = true
        llm.stop()
        taak?.cancel()
    }

    companion object {
        const val GESTOPT = " …(gestopt)"

        val Factory = viewModelFactory {
            initializer {
                val c = (this[APPLICATION_KEY] as DocuMindApp).container
                ChatViewModel(createSavedStateHandle(), c.chatRepository, c.llmEngine)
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
