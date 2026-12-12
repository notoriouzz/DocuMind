package nl.documind.app.ui.studeren

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.toRoute
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import nl.documind.app.DocuMindApp
import nl.documind.app.data.db.KaartjeEntity
import nl.documind.app.data.db.KaartjeRegel
import nl.documind.app.data.db.StapelRegel
import nl.documind.app.navigation.Flashcards
import nl.documind.app.navigation.Oefenen
import nl.documind.app.navigation.Stapel
import nl.documind.app.study.Beoordeling
import nl.documind.app.study.Fsrs
import nl.documind.app.study.Kaartjes
import nl.documind.app.study.Leerfase
import nl.documind.app.work.StudieWorker
import nl.documind.app.work.Studiesoort

/** De lijst met stapels. */
class FlashcardsViewModel(savedStateHandle: SavedStateHandle, kaartjes: Kaartjes) : ViewModel() {
    /** 0 = van alle documenten. */
    val documentId = savedStateHandle.toRoute<Flashcards>().documentId
    /** Dezelfde lijst, maar dan om een stapel voor een quiz te kiezen. */
    val quiz = savedStateHandle.toRoute<Flashcards>().quiz
    /** null = nog niet geladen. */
    val stapels: StateFlow<List<StapelRegel>?> =
        inScherm(kaartjes.volgStapels().map { alle -> alle.filter { documentId == 0L || it.stapel.documentId == documentId } }, null)

    companion object {
        val Factory = viewModelFactory {
            initializer { FlashcardsViewModel(createSavedStateHandle(), (this[APPLICATION_KEY] as DocuMindApp).container.kaartjes) }
        }
    }
}

/** Eén stapel: de kaartjes bekijken, verbeteren en verwijderen. */
class StapelViewModel(savedStateHandle: SavedStateHandle, private val app: Application, private val kaartjes: Kaartjes) : ViewModel() {
    val id = savedStateHandle.toRoute<Stapel>().id

    val regel: StateFlow<StapelRegel?> = inScherm(kaartjes.volgStapel(id), null)
    val lijst: StateFlow<List<KaartjeEntity>> = inScherm(kaartjes.volgKaartjes(id), emptyList())
    val werk: StateFlow<StudieWerk> = inScherm(volgWerk(app, Studiesoort.FLASHCARDS, id), StudieWerk(bezig = true))

    fun verder() = StudieWorker.start(app, Studiesoort.FLASHCARDS, id)
    fun stop() = StudieWorker.stop(app, Studiesoort.FLASHCARDS, id)
    fun hernoem(naam: String) { viewModelScope.launch { kaartjes.hernoem(id, naam) } }
    fun wijzig(kaartje: KaartjeEntity, vraag: String, antwoord: String) { viewModelScope.launch { kaartjes.wijzigKaartje(kaartje.id, vraag, antwoord) } }
    fun verwijder(kaartje: KaartjeEntity) { viewModelScope.launch { kaartjes.verwijderKaartje(kaartje.id) } }
    fun verwijderStapel(naDien: () -> Unit) {
        stop()
        viewModelScope.launch { kaartjes.verwijder(id); naDien() }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as DocuMindApp
                StapelViewModel(createSavedStateHandle(), app, app.container.kaartjes)
            }
        }
    }
}

/** Eén oefenronde. Wat je nog niet weet, komt achteraan in dezelfde ronde terug; de rest op de dag die [Fsrs] kiest. */
class OefenViewModel(savedStateHandle: SavedStateHandle, private val kaartjes: Kaartjes) : ViewModel() {
    /** Kaartjes die nog komen; de eerste is aan de beurt. null = nog niet geladen. */
    var rij by mutableStateOf<List<KaartjeRegel>?>(null)
        private set
    var omgedraaid by mutableStateOf(false)
        private set
    var gedaan by mutableIntStateOf(0)
        private set

    init {
        viewModelScope.launch { rij = kaartjes.aanDeBeurt(savedStateHandle.toRoute<Oefenen>().stapelId) }
    }

    fun draaiOm() { omgedraaid = true }

    /** Over hoeveel ms het kaartje terugkomt bij antwoord [b]. */
    fun wacht(b: Beoordeling): Long {
        val nu = System.currentTimeMillis()
        return rij!!.first().let { Fsrs.beoordeel(it.kaartje.geheugen, b, nu).volgende - nu }
    }

    fun beoordeel(b: Beoordeling) {
        val huidig = rij?.firstOrNull() ?: return
        if (!omgedraaid) return // dubbele tik: het volgende kaartje is nog niet bekeken
        val nieuw = huidig.kaartje.copy(geheugen = Fsrs.beoordeel(huidig.kaartje.geheugen, b, System.currentTimeMillis()))
        viewModelScope.launch { kaartjes.bewaarAntwoord(nieuw) }
        omgedraaid = false
        val rest = rij!!.drop(1)
        if (nieuw.geheugen.fase == Leerfase.HERHALEN) { gedaan++; rij = rest } else rij = rest + huidig.copy(kaartje = nieuw)
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { OefenViewModel(createSavedStateHandle(), (this[APPLICATION_KEY] as DocuMindApp).container.kaartjes) }
        }
    }
}
