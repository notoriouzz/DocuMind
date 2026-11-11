package nl.documind.app.ui.documenten

import android.database.sqlite.SQLiteConstraintException
import android.graphics.Bitmap
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import nl.documind.app.R
import nl.documind.app.data.DocumentRepository
import nl.documind.app.data.NaamBestaatAlException
import nl.documind.app.data.db.DocumentEntity
import nl.documind.app.data.db.MapEntity
import nl.documind.app.data.db.TagEntity
import nl.documind.app.pdf.Miniaturen

/**
 * Gedeelde acties voor schermen met een documentenlijst (Documenten en Bibliotheek):
 * hernoemen, verwijderen, favoriet, map, tags en miniaturen.
 */
abstract class DocumentLijstViewModel(
    protected val repository: DocumentRepository,
    private val miniaturen: Miniaturen,
) : ViewModel() {

    val mappen: StateFlow<List<MapEntity>> = repository.volgMappen()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val tags: StateFlow<List<TagEntity>> = repository.volgTags()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Korte melding voor de gebruiker (tekst-id), bijv. "Deze naam bestaat al". */
    private val _melding = MutableStateFlow<Int?>(null)
    val melding: StateFlow<Int?> = _melding.asStateFlow()
    fun meldingGetoond() { _melding.value = null }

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

    /** Meerdere documenten tegelijk verwijderen (database + PDF + miniatuur). */
    fun verwijderAlle(documenten: List<DocumentEntity>) {
        viewModelScope.launch {
            documenten.forEach {
                repository.verwijderDocument(it.id)
                miniaturen.verwijder(it.hash)
            }
        }
    }

    /** Mislukt document opnieuw laten lezen (de achtergrondtaak start het scherm zelf). */
    fun opnieuwLezen(id: Long) {
        viewModelScope.launch { repository.opnieuwLezen(id) }
    }

    fun zetFavoriet(id: Long, favoriet: Boolean) {
        viewModelScope.launch { repository.zetFavoriet(id, favoriet) }
    }

    fun verplaatsNaarMap(id: Long, mapId: Long?) {
        viewModelScope.launch { repository.verplaatsNaarMap(id, mapId) }
    }

    /** Nieuwe map maken en het document er meteen in zetten. Bestaat de naam al, dan die map gebruiken. */
    fun verplaatsNaarNieuweMap(id: Long, naam: String) {
        if (naam.isBlank()) return
        viewModelScope.launch {
            val bestaande = mappen.value.firstOrNull { it.naam.equals(naam.trim(), ignoreCase = true) }
            val mapId = bestaande?.id ?: veilig(R.string.naam_bestaat_al) { repository.maakMap(naam) } ?: return@launch
            repository.verplaatsNaarMap(id, mapId)
        }
    }

    fun voegTagToe(id: Long, naam: String) {
        if (naam.isBlank()) return
        viewModelScope.launch { repository.voegTagToe(id, naam) }
    }

    fun verwijderTagVan(id: Long, tagId: Long) {
        viewModelScope.launch { repository.verwijderTagVan(id, tagId) }
    }

    /** Het PDF-bestand van een document (om te delen). */
    fun bestandVan(document: DocumentEntity): java.io.File = repository.bestandVan(document)

    suspend fun miniatuur(document: DocumentEntity): Bitmap? =
        miniaturen.haal(document.hash, repository.bestandVan(document))

    /** Voert [blok] uit; bij een dubbele naam (database-regel) een melding in plaats van een crash. */
    protected suspend fun <T> veilig(@StringRes foutmelding: Int, blok: suspend () -> T): T? = try {
        blok()
    } catch (_: SQLiteConstraintException) {
        _melding.value = foutmelding
        null
    } catch (_: NaamBestaatAlException) {
        _melding.value = foutmelding
        null
    }
}
