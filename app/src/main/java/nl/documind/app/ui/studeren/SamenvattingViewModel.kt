package nl.documind.app.ui.studeren

import android.app.Application
import androidx.compose.runtime.getValue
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
import androidx.work.WorkInfo
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import nl.documind.app.DocuMindApp
import nl.documind.app.ai.LlmEngine
import nl.documind.app.ai.ModelStand
import nl.documind.app.ai.ModelToestand
import nl.documind.app.data.DocumentRepository
import nl.documind.app.data.db.DocumentEntity
import nl.documind.app.data.db.KaartjeEntity
import nl.documind.app.data.db.SamenvattingDeel
import nl.documind.app.data.db.SamenvattingRegel
import nl.documind.app.data.db.VerwerkStatus
import nl.documind.app.navigation.NieuweStudie
import nl.documind.app.navigation.Samenvatting
import nl.documind.app.navigation.Samenvattingen
import nl.documind.app.study.Hoofdstuk
import nl.documind.app.study.Kaartjes
import nl.documind.app.study.Keuze
import nl.documind.app.study.Samenvatplan
import nl.documind.app.study.Samenvatter
import nl.documind.app.work.StudieWorker
import nl.documind.app.work.Studiesoort
import kotlin.math.ceil

/** Stand van de achtergrondtaak: bezig (met voortgang), of gestopt met een fout. */
data class StudieWerk(val bezig: Boolean = false, val klaar: Int = 0, val totaal: Int = 0, val fout: String? = null)

internal fun volgWerk(app: Application, id: Long): Flow<StudieWerk> = StudieWorker.volg(app, id).map { info ->
    when {
        info == null -> StudieWerk()
        !info.state.isFinished -> StudieWerk(bezig = true, info.progress.getInt(StudieWorker.KLAAR, 0), info.progress.getInt(StudieWorker.TOTAAL, 0))
        info.state == WorkInfo.State.FAILED -> StudieWerk(fout = info.outputData.getString(StudieWorker.FOUT))
        else -> StudieWerk()
    }
}

internal fun <T> ViewModel.inScherm(flow: Flow<T>, begin: T): StateFlow<T> = flow.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), begin)

/** De lijst met gemaakte samenvattingen. */
class SamenvattingenViewModel(savedStateHandle: SavedStateHandle, samenvatter: Samenvatter) : ViewModel() {
    /** 0 = van alle documenten. */
    val documentId = savedStateHandle.toRoute<Samenvattingen>().documentId
    /** null = nog niet geladen. */
    val regels: StateFlow<List<SamenvattingRegel>?> =
        inScherm(samenvatter.volgAlle().map { alle -> alle.filter { documentId == 0L || it.samenvatting.documentId == documentId } }, null)

    companion object {
        val Factory = viewModelFactory {
            initializer { SamenvattingenViewModel(createSavedStateHandle(), (this[APPLICATION_KEY] as DocuMindApp).container.samenvatter) }
        }
    }
}

/** Kiezen waar een nieuwe samenvatting of stapel flashcards over gaat: document, hoofdstukken of pagina's, en de naam. */
class NieuweStudieViewModel(
    savedStateHandle: SavedStateHandle,
    private val app: Application,
    documentRepository: DocumentRepository,
    private val samenvatter: Samenvatter,
    private val kaartjes: Kaartjes,
    llm: LlmEngine,
) : ViewModel() {
    private val route = savedStateHandle.toRoute<NieuweStudie>()
    val soort = route.soort
    val model: StateFlow<ModelToestand> = llm.toestand
    val documenten: StateFlow<List<DocumentEntity>?> = inScherm(documentRepository.volgDocumenten().map { d -> d.sortedBy { it.titel.lowercase() } }, null)

    var document by mutableStateOf<DocumentEntity?>(null)
        private set
    /** null = nog aan het laden; leeg = geen hoofdstukken herkend. */
    var hoofdstukken by mutableStateOf<List<Hoofdstuk>?>(null)
        private set
    /** Nergens leesbare tekst, bijvoorbeeld bij een te donkere foto. */
    var zonderTekst by mutableStateOf(false)
        private set
    var gekozen by mutableStateOf(emptySet<Int>())
        private set
    var opPaginas by mutableStateOf(false)
        private set
    var van by mutableStateOf("")
        private set
    var tot by mutableStateOf("")
        private set
    /** Zelf ingetypte naam; null = het voorstel van de app. */
    private var eigenNaam by mutableStateOf<String?>(null)
    var minuten by mutableStateOf<Int?>(null)
        private set
    var fout by mutableStateOf<String?>(null)
        private set
    /** Vragen die in het gekozen deel van het document staan (alleen bij flashcards); null = nog aan het zoeken. */
    var eigenVragen by mutableStateOf<List<KaartjeEntity>?>(null)
        private set
    private var bezig = false
    private var schatting: Job? = null

    /** Er wordt zonder te kiezen begonnen: wachten tot de tekst gelezen is, en kijken of het document kort genoeg is. */
    var meteen by mutableStateOf(route.meteen && llm.toestand.value.stand != ModelStand.GEEN_MODEL)
        private set
    /** De samenvatting die zonder te kiezen is begonnen, of er al was. */
    var gemaakt by mutableStateOf<Long?>(null)
        private set
    /** Hoeveel samenvattingen er al zijn van het document waar je vandaan komt. */
    val eerdere: StateFlow<Int> = inScherm(samenvatter.volgAlle().map { alle -> if (route.meteen) alle.count { it.samenvatting.documentId == route.documentId } else 0 }, 0)

    init {
        viewModelScope.launch {
            if (meteen) {
                val d = documentRepository.volgDocument(route.documentId).first { it == null || it.verwerkStatus == VerwerkStatus.KLAAR.name || it.verwerkStatus == VerwerkStatus.FOUT.name }
                if (d?.verwerkStatus == VerwerkStatus.KLAAR.name) gemaakt = vatKortSamen(d)
                if (gemaakt != null) return@launch
                meteen = false
            }
            val alle = documentRepository.volgDocumenten().first()
            (alle.firstOrNull { it.id == route.documentId } ?: alle.singleOrNull())?.let { kies(it) }
        }
    }

    /** @return de samenvatting van het hele document, of null als het daar te lang voor is of geen tekst heeft: dan kies je zelf. */
    private suspend fun vatKortSamen(d: DocumentEntity): Long? {
        val alles = samenvatter.heleDocument(d.id, d.aantalPaginas)
        val plan = samenvatter.plan(d.id, alles)
        if (plan.isEmpty() || Samenvatplan.stappen(plan) > MAX_METEEN) return null
        val al = samenvatter.volgAlle().first().firstOrNull { it.samenvatting.documentId == d.id && it.samenvatting.keuze == alles.alsTekst() }?.samenvatting
        val id = al?.id ?: samenvatter.maakAan(d.id, alles, d.titel)
        if (al?.klaar != true) StudieWorker.start(app, id)
        return id
    }

    /** De keuze als die klopt, anders null. */
    val keuze: Keuze?
        get() {
            val d = document ?: return null
            if (d.verwerkStatus != VerwerkStatus.KLAAR.name) return null
            if (!opPaginas) return if (gekozen.isEmpty()) null else Keuze.Hoofdstukken(gekozen.sorted())
            val v = van.toIntOrNull() ?: return null
            val t = tot.toIntOrNull() ?: return null
            return if (v in 1..t && t <= d.aantalPaginas) Keuze.Paginas(v - 1, t - 1) else null
        }

    val naam: String get() = eigenNaam ?: keuze?.let { Samenvatplan.naam(it, hoofdstukken.orEmpty()) }.orEmpty()

    val paginas: Int
        get() = when (val k = keuze) {
            null -> 0
            is Keuze.Paginas -> k.tot - k.van + 1
            is Keuze.Hoofdstukken -> k.nummers.mapNotNull { hoofdstukken?.getOrNull(it) }.flatMapTo(mutableSetOf()) { it.paginaVan..it.paginaTot }.size
        }

    fun kies(d: DocumentEntity) {
        document = d
        hoofdstukken = null
        zonderTekst = false
        gekozen = emptySet()
        van = "1"
        tot = minOf(d.aantalPaginas, 10).toString()
        eigenNaam = null
        viewModelScope.launch {
            val h = samenvatter.hoofdstukken(d.id)
            if (document?.id != d.id) return@launch
            zonderTekst = d.verwerkStatus == VerwerkStatus.KLAAR.name && h.isEmpty() && samenvatter.plan(d.id, Keuze.Paginas(0, d.aantalPaginas - 1)).isEmpty()
            hoofdstukken = h
            opPaginas = h.isEmpty()
            schat()
        }
    }

    fun wissel(nummer: Int) { gekozen = if (nummer in gekozen) gekozen - nummer else gekozen + nummer; schat() }
    fun alles(aan: Boolean) { gekozen = if (aan) hoofdstukken.orEmpty().indices.toSet() else emptySet(); schat() }
    fun zetOpPaginas(aan: Boolean) { opPaginas = aan; schat() }
    fun zetVan(t: String) { van = t.filter { it.isDigit() }.take(5); schat() }
    fun zetTot(t: String) { tot = t.filter { it.isDigit() }.take(5); schat() }
    fun zetNaam(t: String) { eigenNaam = t }

    private fun schat() {
        fout = null
        schatting?.cancel()
        val d = document
        val k = keuze
        eigenVragen = null
        if (d == null || k == null) { minuten = null; return }
        schatting = viewModelScope.launch {
            if (soort == Studiesoort.FLASHCARDS) { eigenVragen = kaartjes.eigenVragen(d.id, k); return@launch }
            val plan = if (k is Keuze.Hoofdstukken) k.nummers.mapNotNull { hoofdstukken?.getOrNull(it) } else samenvatter.plan(d.id, k)
            minuten = ceil(Samenvatplan.stappen(plan) * SECONDEN_PER_STAP / 60.0).toInt().coerceAtLeast(1)
        }
    }

    fun maak(onGemaakt: (Long) -> Unit) {
        val d = document ?: return
        val k = keuze ?: return
        if (bezig) return
        bezig = true
        viewModelScope.launch {
            try {
                val echteNaam = naam.ifBlank { Samenvatplan.naam(k, hoofdstukken.orEmpty()) }
                val id = when (soort) {
                    Studiesoort.SAMENVATTING -> samenvatter.maakAan(d.id, k, echteNaam).also { StudieWorker.start(app, it) }
                    Studiesoort.FLASHCARDS -> kaartjes.maakAan(d.id, k, echteNaam, eigenVragen?.ifEmpty { null } ?: return@launch)
                }
                onGemaakt(id)
            } catch (e: IllegalStateException) { // geen tekst op deze pagina's
                fout = e.message
            } finally {
                bezig = false
            }
        }
    }

    companion object {
        /** Gemeten op de S22+ (zie PROJECT_STATUS.md, 6.1). */
        private const val SECONDEN_PER_STAP = 15
        /** Tot zoveel stappen (± 3 minuten) begint Samenvatten in een document meteen. */
        private const val MAX_METEEN = 12

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as DocuMindApp
                val c = app.container
                NieuweStudieViewModel(createSavedStateHandle(), app, c.documentRepository, c.samenvatter, c.kaartjes, c.llmEngine)
            }
        }
    }
}

/** Eén samenvatting: lezen, verdergaan, stoppen, naam wijzigen en verwijderen. */
class SamenvattingViewModel(savedStateHandle: SavedStateHandle, private val app: Application, private val samenvatter: Samenvatter) : ViewModel() {
    private val id = savedStateHandle.toRoute<Samenvatting>().id

    val regel: StateFlow<SamenvattingRegel?> = inScherm(samenvatter.volg(id), null)
    val delen: StateFlow<List<SamenvattingDeel>> = inScherm(samenvatter.volgDelen(id), emptyList())
    val werk: StateFlow<StudieWerk> = inScherm(volgWerk(app, id), StudieWerk(bezig = true))

    fun verder() = StudieWorker.start(app, id)
    fun stop() = StudieWorker.stop(app, id)
    fun hernoem(naam: String) { viewModelScope.launch { samenvatter.hernoem(id, naam) } }
    fun verwijder(naDien: () -> Unit) {
        stop()
        viewModelScope.launch { samenvatter.verwijder(id); naDien() }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as DocuMindApp
                SamenvattingViewModel(createSavedStateHandle(), app, app.container.samenvatter)
            }
        }
    }
}
