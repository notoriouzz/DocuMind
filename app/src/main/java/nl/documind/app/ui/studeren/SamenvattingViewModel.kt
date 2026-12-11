package nl.documind.app.ui.studeren

import android.app.Application
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.toRoute
import androidx.work.WorkInfo
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import nl.documind.app.DocuMindApp
import nl.documind.app.ai.LlmEngine
import nl.documind.app.ai.ModelToestand
import nl.documind.app.data.DocumentRepository
import nl.documind.app.data.db.DocumentEntity
import nl.documind.app.data.db.SamenvattingEntity
import nl.documind.app.data.db.VerwerkStatus
import nl.documind.app.navigation.Samenvatting
import nl.documind.app.study.Samenvatter
import nl.documind.app.work.SamenvatWorker

/** Stand van de achtergrondtaak: bezig (met voortgang), of gestopt met een fout. */
data class SamenvatWerk(val bezig: Boolean = false, val klaar: Int = 0, val totaal: Int = 0, val fout: String? = null)

/** Samenvatting van één document: bekijken, maken, stoppen en verwijderen. */
@OptIn(ExperimentalCoroutinesApi::class)
class SamenvattingViewModel(
    savedStateHandle: SavedStateHandle,
    private val app: Application,
    documenten: DocumentRepository,
    private val samenvatter: Samenvatter,
    llm: LlmEngine,
) : ViewModel() {

    val documentId = savedStateHandle.toRoute<Samenvatting>().documentId

    val document: StateFlow<DocumentEntity?> = documenten.volgDocument(documentId).inScherm(null)
    /** null = nog niet geladen. */
    val samenvattingen: StateFlow<List<SamenvattingEntity>?> = samenvatter.volg(documentId).inScherm(null)
    val model: StateFlow<ModelToestand> = llm.toestand

    val werk: StateFlow<SamenvatWerk> = SamenvatWorker.volg(app, documentId).map { info ->
        when {
            info == null -> SamenvatWerk()
            !info.state.isFinished -> SamenvatWerk(bezig = true, info.progress.getInt(SamenvatWorker.KLAAR, 0), info.progress.getInt(SamenvatWorker.TOTAAL, 0))
            info.state == WorkInfo.State.FAILED -> SamenvatWerk(fout = info.outputData.getString(SamenvatWorker.FOUT))
            else -> SamenvatWerk()
        }
    }.inScherm(SamenvatWerk())

    /** Geschatte duur in minuten; null als het document nog niet ingedeeld is. */
    val minuten: StateFlow<Int?> = document.map { it?.verwerkStatus == VerwerkStatus.KLAAR.name }.distinctUntilChanged()
        .mapLatest { klaar -> if (klaar) (samenvatter.stappen(documentId) * SECONDEN_PER_STAP / 60).coerceAtLeast(1) else null }
        .inScherm(null)

    fun start() = SamenvatWorker.start(app, documentId)
    fun stop() = SamenvatWorker.stop(app, documentId)
    fun wis() { viewModelScope.launch { samenvatter.wis(documentId) } }

    private fun <T> Flow<T>.inScherm(begin: T): StateFlow<T> = stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), begin)

    companion object {
        /** Gemeten op de S22+ (zie PROJECT_STATUS.md, 6.1). */
        private const val SECONDEN_PER_STAP = 18

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as DocuMindApp
                val c = app.container
                SamenvattingViewModel(createSavedStateHandle(), app, c.documentRepository, c.samenvatter, c.llmEngine)
            }
        }
    }
}

/** Document in de lijst; [klaar] null = nog geen samenvatting, false = deels. */
data class SamenvattingRegel(val document: DocumentEntity, val klaar: Boolean?)

class SamenvattingenViewModel(documenten: DocumentRepository, samenvatter: Samenvatter) : ViewModel() {
    val regels: StateFlow<List<SamenvattingRegel>?> = combine(documenten.volgDocumenten(), samenvatter.volgStand()) { docs, stand ->
        val klaar = stand.associate { it.documentId to it.klaar }
        docs.sortedBy { it.titel.lowercase() }.map { SamenvattingRegel(it, klaar[it.id]) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val c = (this[APPLICATION_KEY] as DocuMindApp).container
                SamenvattingenViewModel(c.documentRepository, c.samenvatter)
            }
        }
    }
}
