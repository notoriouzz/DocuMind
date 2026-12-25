package nl.documind.app.ui.zoeken

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.stateIn
import nl.documind.app.DocuMindApp
import nl.documind.app.data.NogTeLezen
import nl.documind.app.data.ZoekGroep
import nl.documind.app.data.ZoekRepository
import nl.documind.app.data.ZoekVraag
import nl.documind.app.rag.Fragment
import nl.documind.app.rag.Ophaler

/** Uitkomst van een zoekopdracht, gegroepeerd per document. */
data class ZoekUitkomst(
    val term: String,
    val groepen: List<ZoekGroep>,
    /** Op hoeveel pagina's samen. */
    val aantal: Int,
    /** Stukken die er qua betekenis het best bij passen; leeg = niet gezocht of niets gevonden. */
    val passend: List<Fragment> = emptyList(),
    /** Er wordt nog op betekenis gezocht. */
    val bezig: Boolean = false,
)

@OptIn(FlowPreview::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class ZoekViewModel(private val zoeken: ZoekRepository, private val ophaler: Ophaler) : ViewModel() {

    private val _term = MutableStateFlow("")
    val term: StateFlow<String> = _term.asStateFlow()

    /** null = nog niets gezocht. Zoekt pas als je even stopt met typen (300 ms). */
    val uitkomst: StateFlow<ZoekUitkomst?> = _term
        .map { it.trim() }
        .distinctUntilChanged()
        .debounce(300)
        .transformLatest { t ->
            if (t.length < 2) { emit(null); return@transformLatest }
            val treffers = zoeken.zoek(t)
            // Eén woord dat gewoon ergens staat: dan zijn die plekken het antwoord. Anders ook zoeken op betekenis.
            val opBetekenis = treffers.isEmpty() || ZoekVraag.woorden(t).size > 1
            val woorden = ZoekUitkomst(t, treffers, treffers.sumOf { it.aantal }, bezig = opBetekenis)
            emit(woorden)
            // Het zoekmodel is zwaarder: pas als je echt klaar bent met typen
            if (opBetekenis) { delay(500); emit(woorden.copy(passend = ophaler.fragmenten(t, maxAantal = MAX_PASSEND), bezig = false)) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Zonder zoekmodel hoeven er geen stukken op betekenis klaargezet te worden. */
    val nogTeLezen: StateFlow<NogTeLezen> = zoeken.nogTeLezen.map { if (ophaler.zoektOpBetekenis) it else it.copy(stukken = 0) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NogTeLezen())

    fun zoek(nieuw: String) { _term.value = nieuw }

    companion object {
        private const val MAX_PASSEND = 5

        val Factory = viewModelFactory {
            initializer {
                (this[APPLICATION_KEY] as DocuMindApp).container.let { ZoekViewModel(it.zoekRepository, it.ophaler) }
            }
        }
    }
}
