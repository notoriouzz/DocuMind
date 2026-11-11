package nl.documind.app.ui.zoeken

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import nl.documind.app.DocuMindApp
import nl.documind.app.data.ZoekRepository
import nl.documind.app.data.db.Zoektreffer

/** Uitkomst van een zoekopdracht, gegroepeerd per document. */
data class ZoekUitkomst(
    val term: String,
    val groepen: List<Pair<String, List<Zoektreffer>>>,
    val aantal: Int,
)

@OptIn(FlowPreview::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class ZoekViewModel(private val zoeken: ZoekRepository) : ViewModel() {

    private val _term = MutableStateFlow("")
    val term: StateFlow<String> = _term.asStateFlow()

    /** null = nog niets gezocht. Zoekt pas als je even stopt met typen (300 ms). */
    val uitkomst: StateFlow<ZoekUitkomst?> = _term
        .map { it.trim() }
        .distinctUntilChanged()
        .debounce(300)
        .mapLatest { t ->
            if (t.length < 2) null
            else {
                val treffers = zoeken.zoek(t)
                ZoekUitkomst(t, treffers.groupBy { it.titel }.toList(), treffers.size)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun zoek(nieuw: String) { _term.value = nieuw }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                ZoekViewModel((this[APPLICATION_KEY] as DocuMindApp).container.zoekRepository)
            }
        }
    }
}
