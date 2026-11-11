package nl.documind.app.ui.bibliotheek

import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import nl.documind.app.DocuMindApp
import nl.documind.app.R
import nl.documind.app.data.DocumentRepository
import nl.documind.app.data.DocumentWeergave
import nl.documind.app.data.Zoeken
import nl.documind.app.data.db.MapEntity
import nl.documind.app.data.db.TagEntity
import nl.documind.app.pdf.Miniaturen
import nl.documind.app.ui.documenten.DocumentLijstViewModel
import nl.documind.app.ui.documenten.DocumentenViewModel

/** Welke documenten de bibliotheek toont. */
sealed interface Filter {
    data object Alles : Filter
    data object Favorieten : Filter
    data class InMap(val mapId: Long) : Filter
    data class MetTag(val tagId: Long) : Filter
}

class BibliotheekViewModel(
    repository: DocumentRepository,
    miniaturen: Miniaturen,
) : DocumentLijstViewModel(repository, miniaturen) {

    private val _zoekterm = MutableStateFlow("")
    val zoekterm: StateFlow<String> = _zoekterm.asStateFlow()

    private val _filter = MutableStateFlow<Filter>(Filter.Alles)
    val filter: StateFlow<Filter> = _filter.asStateFlow()

    /** null = nog aan het laden. */
    val resultaten: StateFlow<List<DocumentWeergave>?> =
        combine(repository.volgWeergaven(), _zoekterm, _filter, repository.volgMappen(), repository.volgTags()) { alle, term, f, mappen, tags ->
            filterLijst(alle, term, geldig(f, mappen, tags))
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun zoek(term: String) { _zoekterm.value = term }
    fun kiesFilter(f: Filter) { _filter.value = f }

    // ---------- Beheren ----------
    fun maakMap(naam: String) {
        if (naam.isBlank()) return
        viewModelScope.launch { veilig(R.string.naam_bestaat_al) { repository.maakMap(naam) } }
    }

    fun hernoemMap(id: Long, naam: String) {
        if (naam.isBlank()) return
        viewModelScope.launch { veilig(R.string.naam_bestaat_al) { repository.hernoemMap(id, naam) } }
    }

    fun verwijderMap(id: Long) {
        viewModelScope.launch {
            repository.verwijderMap(id)
            if (_filter.value == Filter.InMap(id)) _filter.value = Filter.Alles
        }
    }

    fun verwijderTag(id: Long) {
        viewModelScope.launch {
            repository.verwijderTag(id)
            if (_filter.value == Filter.MetTag(id)) _filter.value = Filter.Alles
        }
    }

    companion object {
        /** Een filter op een map/tag die niet meer bestaat, valt terug op "Alles". */
        private fun geldig(f: Filter, mappen: List<MapEntity>, tags: List<TagEntity>): Filter = when (f) {
            is Filter.InMap -> if (mappen.any { it.id == f.mapId }) f else Filter.Alles
            is Filter.MetTag -> if (tags.any { it.id == f.tagId }) f else Filter.Alles
            else -> f
        }

        /** Filtert en zoekt; resultaat alfabetisch op titel. */
        fun filterLijst(alle: List<DocumentWeergave>, zoekterm: String, filter: Filter): List<DocumentWeergave> =
            alle.asSequence()
                .filter { w ->
                    when (filter) {
                        Filter.Alles -> true
                        Filter.Favorieten -> w.document.favoriet
                        is Filter.InMap -> w.document.mapId == filter.mapId
                        is Filter.MetTag -> w.tags.any { it.id == filter.tagId }
                    }
                }
                .filter { Zoeken.past(it.document.titel, zoekterm) }
                .sortedWith { a, b -> DocumentenViewModel.vergelijkTitels(a.document.titel, b.document.titel) }
                .toList()

        val Factory = viewModelFactory {
            initializer {
                val c = (this[APPLICATION_KEY] as DocuMindApp).container
                BibliotheekViewModel(c.documentRepository, c.miniaturen)
            }
        }
    }
}
