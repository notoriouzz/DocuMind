package nl.documind.app.ui.instellingen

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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import nl.documind.app.DocuMindApp
import nl.documind.app.data.DocumentRepository
import nl.documind.app.data.Instellingen
import nl.documind.app.data.InstellingenRepository
import nl.documind.app.data.ThemaKeuze
import nl.documind.app.pdf.Miniaturen

data class Opslaggebruik(val aantalDocumenten: Int, val documentenBytes: Long, val miniaturenBytes: Long)

class InstellingenViewModel(
    private val instellingen: InstellingenRepository,
    documenten: DocumentRepository,
    private val miniaturen: Miniaturen,
    gamificatie: nl.documind.app.study.GamificatieRepository,
) : ViewModel() {

    /** Spelstand (voor de vrijgespeelde kleurenpaletten). */
    val spel: StateFlow<nl.documind.app.study.Spelstand> = gamificatie.stand
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), nl.documind.app.study.Spelstand())

    fun zetGamificatie(aan: Boolean) {
        viewModelScope.launch { instellingen.zetGamificatie(aan) }
    }

    fun zetPalet(palet: nl.documind.app.study.Palet) {
        viewModelScope.launch { instellingen.zetPalet(palet) }
    }

    val huidig: StateFlow<Instellingen?> = instellingen.instellingen
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val miniaturenBytes = MutableStateFlow(0L)

    val opslag: StateFlow<Opslaggebruik?> =
        combine(documenten.volgDocumenten(), documenten.volgTotaleGrootte(), miniaturenBytes) { docs, bytes, mini ->
            Opslaggebruik(docs.size, bytes, mini)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _bezigMetWissen = MutableStateFlow(false)
    val bezigMetWissen: StateFlow<Boolean> = _bezigMetWissen.asStateFlow()

    init {
        ververs()
    }

    fun ververs() {
        viewModelScope.launch { miniaturenBytes.value = miniaturen.grootte() }
    }

    fun zetThema(keuze: ThemaKeuze) {
        viewModelScope.launch { instellingen.zetThema(keuze) }
    }

    fun zetDynamischeKleuren(aan: Boolean) {
        viewModelScope.launch { instellingen.zetDynamischeKleuren(aan) }
    }

    fun wisMiniaturen() {
        viewModelScope.launch {
            _bezigMetWissen.value = true
            miniaturen.wisAlles()
            miniaturenBytes.value = miniaturen.grootte()
            _bezigMetWissen.value = false
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val c = (this[APPLICATION_KEY] as DocuMindApp).container
                InstellingenViewModel(c.instellingenRepository, c.documentRepository, c.miniaturen, c.gamificatie)
            }
        }
    }
}
