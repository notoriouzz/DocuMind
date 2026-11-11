package nl.documind.app.ui.documenten

import android.graphics.Bitmap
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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.documind.app.DocuMindApp
import nl.documind.app.data.DocumentImporter
import nl.documind.app.data.DocumentRepository
import nl.documind.app.data.ImportResultaat
import nl.documind.app.data.InstellingenRepository
import nl.documind.app.data.Sortering
import nl.documind.app.data.db.DocumentEntity
import nl.documind.app.pdf.Miniaturen
import java.text.Collator
import java.util.Locale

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
    private val instellingen: InstellingenRepository,
    private val miniaturen: Miniaturen,
) : ViewModel() {

    val sortering: StateFlow<Sortering> = instellingen.instellingen.map { it.sortering }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Sortering.NIEUWSTE)

    /** null = nog aan het laden (dan tonen we nog geen "leeg"-tekst). */
    val documenten: StateFlow<List<DocumentEntity>?> =
        combine(repository.volgDocumenten(), instellingen.instellingen) { lijst, inst -> sorteer(lijst, inst.sortering) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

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

    fun zetSortering(nieuw: Sortering) {
        viewModelScope.launch { instellingen.zetSortering(nieuw) }
    }

    fun hernoem(id: Long, titel: String) {
        if (titel.isBlank()) return
        viewModelScope.launch { repository.hernoem(id, titel) }
    }

    fun verwijder(document: DocumentEntity) {
        viewModelScope.launch {
            repository.verwijderDocument(document.id)
            miniaturen.verwijder(document.hash)
        }
    }

    suspend fun miniatuur(document: DocumentEntity): Bitmap? =
        miniaturen.haal(document.hash, repository.bestandVan(document))

    companion object {
        private val collator: Collator = Collator.getInstance(Locale.forLanguageTag("nl-NL")).apply { strength = Collator.PRIMARY }

        /** Sorteert de lijst; titels op Nederlandse alfabetische volgorde (hoofdletters/accenten maken niet uit). */
        fun sorteer(lijst: List<DocumentEntity>, sortering: Sortering): List<DocumentEntity> = when (sortering) {
            Sortering.NIEUWSTE -> lijst.sortedByDescending { it.toegevoegdOp }
            Sortering.TITEL -> lijst.sortedWith { a, b -> collator.compare(a.titel, b.titel) }
            Sortering.LAATST_GEOPEND -> lijst.sortedWith(
                compareByDescending<DocumentEntity> { it.laatstGeopendOp ?: 0L }.thenByDescending { it.toegevoegdOp }
            )
        }

        val Factory = viewModelFactory {
            initializer {
                val c = (this[APPLICATION_KEY] as DocuMindApp).container
                DocumentenViewModel(c.documentRepository, c.documentImporter, c.instellingenRepository, c.miniaturen)
            }
        }
    }
}
