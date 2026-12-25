package nl.documind.app.ui.instellingen

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import nl.documind.app.DocuMindApp
import nl.documind.app.data.DocumentRepository
import nl.documind.app.data.Instellingen
import nl.documind.app.data.InstellingenRepository
import nl.documind.app.data.StemKeuze
import nl.documind.app.data.ThemaKeuze

data class Opslaggebruik(val aantalDocumenten: Int, val documentenBytes: Long)

class InstellingenViewModel(
    private val instellingen: InstellingenRepository,
    documenten: DocumentRepository,
) : ViewModel() {

    val huidig: StateFlow<Instellingen?> = instellingen.instellingen
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val opslag: StateFlow<Opslaggebruik?> =
        combine(documenten.volgDocumenten(), documenten.volgTotaleGrootte()) { docs, bytes -> Opslaggebruik(docs.size, bytes) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun zetThema(keuze: ThemaKeuze) {
        viewModelScope.launch { instellingen.zetThema(keuze) }
    }

    val uitspraak: StateFlow<Map<String, String>> = instellingen.uitspraak.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** De gekozen stem per taal; een taal zonder keuze staat er niet in. */
    val stemmen: StateFlow<Map<String, StemKeuze>> = instellingen.stemmen.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    fun zetStem(keuze: StemKeuze) { viewModelScope.launch { instellingen.zetStem(keuze) } }

    /** [gezegd] null = het woord uit de lijst halen. */
    fun zetUitspraak(woord: String, gezegd: String?) {
        viewModelScope.launch { instellingen.zetUitspraak(woord, gezegd) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val c = (this[APPLICATION_KEY] as DocuMindApp).container
                InstellingenViewModel(c.instellingenRepository, c.documentRepository)
            }
        }
    }
}
