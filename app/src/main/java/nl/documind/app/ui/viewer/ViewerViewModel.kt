package nl.documind.app.ui.viewer

import android.app.Application
import android.graphics.Bitmap
import android.graphics.RectF
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import nl.documind.app.data.ZoekRepository
import nl.documind.app.data.ZoekVraag
import nl.documind.app.data.Instellingen
import nl.documind.app.data.InstellingenRepository
import nl.documind.app.data.LeesKleur
import nl.documind.app.data.Markeerkleur
import nl.documind.app.data.NotitieRepository
import nl.documind.app.data.db.MarkeerwoordEntity
import nl.documind.app.data.db.NotitieEntity
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import nl.documind.app.data.db.KopEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import android.util.LruCache
import android.util.Size
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.toRoute
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.documind.app.DocuMindApp
import nl.documind.app.data.DocumentRepository
import nl.documind.app.navigation.Viewer
import nl.documind.app.pdf.PdfLezer
import nl.documind.app.pdf.woorden
import nl.documind.app.ai.LlmEngine
import nl.documind.app.ai.ModelStand
import nl.documind.app.study.Kleurtags
import kotlinx.coroutines.CancellationException
import java.util.TreeMap

sealed interface ViewerStatus {
    data object Laden : ViewerStatus
    data class Fout(val reden: Reden) : ViewerStatus
    data class Klaar(val titel: String, val maten: List<Size>, val startPagina: Int) : ViewerStatus

    enum class Reden { NIET_GEVONDEN, BESTAND_WEG, ONLEESBAAR }
}

/** Hoe het staat met het kiezen van woorden door de AI. */
sealed interface AiKleuren {
    data object Rust : AiKleuren
    data object Bezig : AiKleuren
    data object GeenTekst : AiKleuren
    data class Klaar(val uitslag: Kleurtags.Uitslag) : AiKleuren
    data class Fout(val reden: String) : AiKleuren
}

class ViewerViewModel(
    savedStateHandle: SavedStateHandle,
    private val repository: DocumentRepository,
    private val zoeken: ZoekRepository,
    private val app: Application,
    private val instellingen: InstellingenRepository,
    private val notities: NotitieRepository,
    private val kleurtags: Kleurtags,
    llm: LlmEngine,
    private val voorlezer: Voorlezer,
) : ViewModel() {

    private val route = savedStateHandle.toRoute<Viewer>()
    val documentId = route.documentId

    // ---------- Leesmodus (paginakleur, tekstweergave, lettergrootte) ----------
    val leesInstellingen: StateFlow<Instellingen> = instellingen.instellingen
        .stateIn(viewModelScope, SharingStarted.Eagerly, Instellingen())

    fun zetLeesKleur(kleur: LeesKleur) { viewModelScope.launch { instellingen.zetLeesKleur(kleur) } }
    fun zetTekstWeergave(aan: Boolean) { viewModelScope.launch { instellingen.zetTekstWeergave(aan) } }
    fun veranderTekstGrootte(stap: Int) {
        viewModelScope.launch { instellingen.zetTekstGrootte(leesInstellingen.value.tekstGrootte + stap) }
    }

    /** Opgeslagen tekst van een pagina (voor de tekstweergave). */
    suspend fun paginaTekst(nr: Int): String? = repository.paginaTekst(documentId, nr)

    // ---------- Voorlezen ----------
    /** Alleen als het om dit document gaat; de [voorlezer] is er voor de hele app. */
    val voorlezen: StateFlow<VoorleesStatus> = voorlezer.status
        .map { if (it.documentId == documentId) it else VoorleesStatus(snelheid = it.snelheid) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, VoorleesStatus())

    /** Begint op [vanafPagina], of met [woord] ≥ 0 bij de zin met dat woord. */
    fun startVoorlezen(vanafPagina: Int, woord: Int = -1) {
        val s = status.value as? ViewerStatus.Klaar ?: return
        voorlezer.start(documentId, s.titel, s.maten.size, vanafPagina, woord)
        VoorleesService.start(app)
    }
    fun hervatVoorlezen() { voorlezer.hervat(); VoorleesService.start(app) }

    /** Op een PDF-pagina getikt tijdens het voorlezen, op [x], [y] in PDF-punten: verder bij die zin. */
    fun leesVanaf(pagina: Int, x: Float, y: Float) {
        viewModelScope.launch {
            val ervoor = lezer?.tekstTot(pagina, x, y) ?: return@launch
            startVoorlezen(pagina, Voorleestekst.maakSchoon(ervoor).woorden().size - 1)
        }
    }

    /** Vlakken van het woord dat nu voorgelezen wordt: pagina (0-based, -1 = geen) en plekken in PDF-punten. */
    private val _voorleesVlakken = MutableStateFlow(-1 to emptyList<RectF>())
    val voorleesVlakken: StateFlow<Pair<Int, List<RectF>>> = _voorleesVlakken.asStateFlow()

    /** Zoekt bij elke nieuwe zin de plek op de pagina (ná de zin ervoor) en loopt daarna per woord mee. */
    private suspend fun volgVoorleesZin() {
        var opPagina = -1
        /** Einde van elke gevonden zin op deze pagina, op volgorde. */
        val eindes = TreeMap<Int, RectF>()
        voorlezen.map { Triple(it.pagina, it.zinNr, it.zin) }.distinctUntilChanged().collectLatest { (pagina, nr, zin) ->
            if (pagina < 0 || zin.isBlank()) { _voorleesVlakken.value = -1 to emptyList(); return@collectLatest }
            if (pagina != opPagina) { eindes.clear(); opPagina = pagina }
            val l = lezer ?: return@collectLatest
            val vanaf = eindes.lowerEntry(nr)?.value
            var plek = l.zinPlek(pagina, zin, vanaf)
            // Niets gevonden na de vorige zin? Dan op de hele pagina zoeken
            if (plek.vlakken.isEmpty() && vanaf != null) plek = l.zinPlek(pagina, zin, null)
            if (plek.vlakken.isNotEmpty()) eindes[nr] = plek.vlakken.last()
            voorlezen.map { it.woord }.distinctUntilChanged().collect { w ->
                // Woord niet gevonden op de pagina? Dan het vorige laten staan; onbekend welk woord → de hele zin
                val woord = (w downTo 0).firstNotNullOfOrNull { plek.perWoord.getOrNull(it)?.ifEmpty { null } }
                _voorleesVlakken.value = pagina to (woord ?: plek.vlakken)
            }
        }
    }

    fun pauzeerVoorlezen() = voorlezer.pauzeer()
    fun stopVoorlezen() = voorlezer.stop()
    fun zetVoorleesSnelheid(snelheid: Float) = voorlezer.zetSnelheid(snelheid)
    fun springVoorlezen(stap: Int) = voorlezer.spring(stap)
    fun zetVoorleesTimer(minuten: Int) = voorlezer.zetTimer(minuten)

    /** Inhoudsopgave (koppen); leeg zolang het document nog niet ingedeeld is of als er geen koppen zijn. */
    val koppen: StateFlow<List<KopEntity>> = repository.volgKoppen(documentId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // ---------- Zoeken binnen dit document ----------
    /** Zoekterm; leeg = niet aan het zoeken. Begint met de term uit het zoekscherm (als die er is). */
    private val _zoekterm = MutableStateFlow(route.zoek)
    val zoekterm: StateFlow<String> = _zoekterm.asStateFlow()

    /** Pagina's (0-based) met een treffer, gesorteerd. */
    private val _trefferPaginas = MutableStateFlow<List<Int>>(emptyList())
    val trefferPaginas: StateFlow<List<Int>> = _trefferPaginas.asStateFlow()
    private var zoekTaak: Job? = null

    fun zoek(term: String) {
        _zoekterm.value = term
        zoekTaak?.cancel()
        zoekTaak = viewModelScope.launch {
            delay(250) // even wachten tot je stopt met typen
            _trefferPaginas.value = if (term.isBlank()) emptyList() else zoeken.paginasMetTreffer(documentId, term)
        }
    }

    /**
     * Markeringen op pagina [index] (in PDF-punten): zoekwoorden (geel, als [zoekAan]) en de eigen markeerwoorden
     * (in hun eigen kleur).
     */
    suspend fun markeringen(index: Int, zoekAan: Boolean, term: String, eigen: List<MarkeerwoordEntity>): List<Markering> {
        val l = lezer ?: return emptyList()
        val zoekWoorden = if (zoekAan) ZoekVraag.woorden(term) else emptyList()
        val alle = (zoekWoorden + eigen.map { it.woord }).distinct()
        if (alle.isEmpty()) return emptyList()
        val perWoord = l.treffersPerWoord(index, alle)
        val kleurVan = eigen.associate { it.woord to it.kleur }
        return perWoord.flatMap { (woord, vlakken) ->
            val kleur = if (woord in zoekWoorden) Markeerkleur.GEEL.argb else kleurVan[woord] ?: Markeerkleur.GEEL.argb
            vlakken.map { Markering(it, kleur) }
        }
    }

    // ---------- Bladwijzers, notities, markeerwoorden ----------
    val bladwijzers: StateFlow<Set<Int>> = notities.volgBladwijzers(documentId).map { l -> l.map { it.paginaNr }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())
    val notitieLijst: StateFlow<List<NotitieEntity>> = notities.volgNotities(documentId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val markeerwoorden: StateFlow<List<MarkeerwoordEntity>> = notities.volgMarkeerwoorden(documentId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun zetBladwijzer(pagina: Int, aan: Boolean) { viewModelScope.launch { notities.zetBladwijzer(documentId, pagina, aan) } }
    fun voegNotitieToe(pagina: Int, tekst: String) { viewModelScope.launch { notities.voegNotitieToe(documentId, pagina, tekst) } }
    fun werkNotitieBij(id: Long, tekst: String) { viewModelScope.launch { notities.werkNotitieBij(id, tekst) } }
    fun verwijderNotitie(id: Long) { viewModelScope.launch { notities.verwijderNotitie(id) } }
    fun voegMarkeerwoordToe(woord: String, kleur: Markeerkleur) { viewModelScope.launch { notities.voegMarkeerwoordToe(documentId, woord, kleur) } }
    fun verwijderMarkeerwoord(id: Long) { viewModelScope.launch { notities.verwijderMarkeerwoord(id) } }

    // ---------- AI-kleurtags ----------
    val aiBeschikbaar: StateFlow<Boolean> = llm.toestand.map { it.stand != ModelStand.GEEN_MODEL }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), llm.isBeschikbaar)
    private val _aiKleuren = MutableStateFlow<AiKleuren>(AiKleuren.Rust)
    val aiKleuren: StateFlow<AiKleuren> = _aiKleuren.asStateFlow()

    /** De AI kiest belangrijke woorden uit de tekst vanaf [pagina] en geeft ze een kleur. */
    fun kiesAiWoorden(pagina: Int) {
        if (_aiKleuren.value == AiKleuren.Bezig) return
        _aiKleuren.value = AiKleuren.Bezig
        viewModelScope.launch {
            _aiKleuren.value = try {
                kleurtags.kies(documentId, pagina)?.let(AiKleuren::Klaar) ?: AiKleuren.GeenTekst
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AiKleuren.Fout(e.message.orEmpty())
            }
        }
    }

    fun wisAiWoorden() { viewModelScope.launch { notities.wisAiMarkeerwoorden(documentId); _aiKleuren.value = AiKleuren.Rust } }

    private val _status = MutableStateFlow<ViewerStatus>(ViewerStatus.Laden)
    val status: StateFlow<ViewerStatus> = _status.asStateFlow()

    private var lezer: PdfLezer? = null

    /** Getekende pagina's in het geheugen; hoogstens 48 MB (± 8 pagina's op normale grootte). */
    private val cache = object : LruCache<String, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 8).coerceAtMost(48L * 1024 * 1024).toInt()
    ) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    init {
        viewModelScope.launch { open() }
    }

    /** PDF-bestand en titel om te delen; null als het document weg is. */
    suspend fun teDelen(): Pair<java.io.File, String>? =
        repository.haalDocument(documentId)?.let { repository.bestandVan(it) to it.titel }

    private suspend fun open() {
        val document = repository.haalDocument(documentId)
            ?: return run { _status.value = ViewerStatus.Fout(ViewerStatus.Reden.NIET_GEVONDEN) }
        val bestand = repository.bestandVan(document)
        if (!bestand.exists()) return run { _status.value = ViewerStatus.Fout(ViewerStatus.Reden.BESTAND_WEG) }

        val geopend = withContext(Dispatchers.IO) { runCatching { PdfLezer.open(bestand) }.getOrNull() }
            ?: return run { _status.value = ViewerStatus.Fout(ViewerStatus.Reden.ONLEESBAAR) }
        lezer = geopend
        viewModelScope.launch { volgVoorleesZin() }
        val aantal = geopend.aantalPaginas
        val eerste = geopend.paginaMaat(0)
            ?: return run { _status.value = ViewerStatus.Fout(ViewerStatus.Reden.ONLEESBAAR) }
        // Snel openen: eerst aannemen dat alle pagina's even groot zijn als pagina 1 ...
        // Start op de gevraagde pagina (vanuit zoeken), anders waar je gebleven was
        val start = (if (route.pagina >= 0) route.pagina else document.laatstePagina).coerceIn(0, (aantal - 1).coerceAtLeast(0))
        if (route.zoek.isNotBlank()) zoek(route.zoek)
        _status.value = ViewerStatus.Klaar(document.titel, List(aantal) { eerste }, start)
        repository.bewaarLeespositie(documentId, start) // markeert ook "laatst geopend"

        // ... en daarna op de achtergrond de echte maten meten (meestal allemaal gelijk)
        val echte = (0 until aantal).map { geopend.paginaMaat(it) ?: eerste }
        if (echte.any { it != eerste }) {
            (_status.value as? ViewerStatus.Klaar)?.let { _status.value = it.copy(maten = echte) }
        }
    }

    /** Pagina als afbeelding, uit de cache of nieuw getekend. */
    suspend fun pagina(index: Int, breedtePx: Int): Bitmap? {
        val sleutel = "$index@$breedtePx"
        cache.get(sleutel)?.let { return it }
        return lezer?.teken(index, breedtePx)?.also { cache.put(sleutel, it) }
    }

    fun bewaarPositie(pagina: Int) {
        viewModelScope.launch { repository.bewaarLeespositie(documentId, pagina) }
    }

    override fun onCleared() {
        val l = lezer ?: return
        // viewModelScope is nu al gestopt; sluiten in een eigen, niet-afbreekbare taak
        CoroutineScope(Dispatchers.IO + NonCancellable).launch { l.sluit() }
        cache.evictAll()
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val c = (this[APPLICATION_KEY] as DocuMindApp).container
                val app = this[APPLICATION_KEY] as DocuMindApp
                ViewerViewModel(createSavedStateHandle(), c.documentRepository, c.zoekRepository, app, c.instellingenRepository, c.notitieRepository, c.kleurtags, c.llmEngine, c.voorlezer)
            }
        }
    }
}
