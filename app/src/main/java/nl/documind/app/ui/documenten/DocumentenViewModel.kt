package nl.documind.app.ui.documenten

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.documind.app.DocuMindApp
import nl.documind.app.data.DocumentImporter
import nl.documind.app.data.DocumentRepository
import nl.documind.app.data.ImportResultaat
import nl.documind.app.data.db.DocumentEntity

/** Wat het importgedeelte van het scherm moet tonen. */
data class ImportStatus(
    val bezig: Boolean = false,
    /** Hoeveel bestanden al klaar zijn / totaal, voor de voortgang. */
    val klaar: Int = 0,
    val totaal: Int = 0,
    /** Uitkomst van de laatste import; het scherm toont hem één keer en meldt dat met [DocumentenViewModel.resultatenGetoond]. */
    val resultaten: List<ImportResultaat>? = null,
)

/**
 * ViewModel = de "logica" achter een scherm. Overleeft het draaien van het scherm,
 * zodat een lopende import niet opnieuw begint.
 */
class DocumentenViewModel(
    private val repository: DocumentRepository,
    private val importer: DocumentImporter,
) : ViewModel() {

    val documenten: StateFlow<List<DocumentEntity>> = repository.volgDocumenten()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _import = MutableStateFlow(ImportStatus())
    val import: StateFlow<ImportStatus> = _import.asStateFlow()

    fun importeer(uris: List<Uri>) {
        if (uris.isEmpty() || _import.value.bezig) return
        viewModelScope.launch {
            _import.value = ImportStatus(bezig = true, klaar = 0, totaal = uris.size)
            val resultaten = uris.mapIndexed { i, uri ->
                importer.importeer(uri).also { _import.update { s -> s.copy(klaar = i + 1) } }
            }
            _import.value = ImportStatus(resultaten = resultaten)
        }
    }

    fun resultatenGetoond() = _import.update { it.copy(resultaten = null) }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as DocuMindApp).container
                DocumentenViewModel(container.documentRepository, container.documentImporter)
            }
        }
    }
}
