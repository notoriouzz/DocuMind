package nl.documind.app.ui.documenten

import android.app.Application
import android.net.Uri
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.Job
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
import nl.documind.app.R
import nl.documind.app.data.DocumentImporter
import nl.documind.app.data.DocumentRepository
import nl.documind.app.data.DocumentWeergave
import nl.documind.app.data.ImportResultaat
import nl.documind.app.data.InstellingenRepository
import nl.documind.app.data.Lijstvorm
import nl.documind.app.data.Sortering
import nl.documind.app.data.Zoeken
import nl.documind.app.data.db.DocumentEntity
import nl.documind.app.invoer.Papierfoto
import nl.documind.app.ui.viewer.VoorleesService
import nl.documind.app.ui.viewer.Voorlezer
import java.text.Collator
import java.text.DateFormat
import java.util.Date
import java.util.Locale

/** Wat het importgedeelte van het scherm moet tonen. */
data class ImportStatus(
    val bezig: Boolean = false,
    /** Hoeveel bestanden al klaar zijn / totaal, voor de voortgang. */
    val klaar: Int = 0,
    val totaal: Int = 0,
    /** Uitkomst van de laatste import; het scherm toont hem één keer en meldt dat met [DocumentenViewModel.resultatenGetoond]. */
    val resultaten: List<ImportResultaat>? = null,
    /** Eén nieuw document van buiten of van papier: meteen openen. */
    val openen: Long? = null,
)

/** Welke documenten de lijst toont. */
sealed interface Filter {
    data object Alles : Filter
    data object Favorieten : Filter
    data class InMap(val mapId: Long) : Filter
    data class MetTag(val tagId: Long) : Filter
}

/**
 * ViewModel = de "logica" achter een scherm. Overleeft het draaien van het scherm,
 * zodat een lopende import niet opnieuw begint.
 */
class DocumentenViewModel(
    repository: DocumentRepository,
    private val importer: DocumentImporter,
    private val instellingen: InstellingenRepository,
    private val voorlezer: Voorlezer,
    private val app: Application,
) : DocumentLijstViewModel(repository) {

    val sortering: StateFlow<Sortering> = instellingen.instellingen.map { it.sortering }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Sortering.NIEUWSTE)

    private val _zoekterm = MutableStateFlow("")
    /** Zoeken op titel (niet in de tekst; dat doet het tabblad Zoeken). */
    val zoekterm: StateFlow<String> = _zoekterm.asStateFlow()

    private val _filter = MutableStateFlow<Filter>(Filter.Alles)
    val filter: StateFlow<Filter> = _filter.asStateFlow()

    /** Gesorteerd, gefilterd en gezocht. null = nog aan het laden (dan tonen we nog geen "leeg"-tekst). */
    val documenten: StateFlow<List<DocumentWeergave>?> =
        combine(repository.volgWeergaven(), instellingen.instellingen, _zoekterm, _filter) { lijst, inst, term, f ->
            val volgorde = sorteer(lijst.map { it.document }, inst.sortering).map { it.id }.withIndex().associate { (i, id) -> id to i }
            filterLijst(lijst.sortedBy { volgorde[it.document.id] }, term, f)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Het laatst geopende document, voor de kaart "Verder lezen". */
    val verderLezen: StateFlow<DocumentWeergave?> = combine(repository.volgWeergaven(), instellingen.instellingen) { lijst, inst -> verderLezen(lijst, inst.verderLezenVanaf) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** De kaart "Verder lezen" weghalen tot er weer een document geopend wordt. Het document en de leespositie blijven. */
    fun verbergVerderLezen() { viewModelScope.launch { instellingen.zetVerderLezenVanaf(System.currentTimeMillis()) } }

    fun toonVerderLezen() { viewModelScope.launch { instellingen.zetVerderLezenVanaf(0) } }

    /** Document dat nu voorgelezen wordt; null = stil. */
    val leestVoor: StateFlow<Long?> = voorlezer.status.map { s -> s.documentId.takeIf { s.speelt } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** De stem gaat verder waar je was, of pauzeert als hij dit document al voorleest. */
    fun wisselVoorlezen(d: DocumentEntity) {
        val s = voorlezer.status.value
        when {
            s.documentId == d.id && s.speelt -> return voorlezer.pauzeer()
            s.documentId == d.id && s.bezig -> voorlezer.hervat()
            else -> voorlezer.start(d.id, d.titel, d.aantalPaginas, d.laatstePagina)
        }
        VoorleesService.start(app)
    }

    fun zoek(term: String) { _zoekterm.value = term }
    fun kiesFilter(f: Filter) { _filter.value = f }

    // ---------- Mappen en tags beheren ----------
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

    private val _import = MutableStateFlow(ImportStatus())
    val import: StateFlow<ImportStatus> = _import.asStateFlow()

    private var bezigMet: Job? = null

    /** Foto's in [uris] worden samen één document. [openen] = daarna meteen naar het document. */
    fun importeer(uris: List<Uri>, openen: Boolean = false) {
        val (fotos, bestanden) = uris.partition { it.scheme != "file" && app.contentResolver.getType(it)?.startsWith("image/") == true }
        val werk = bestanden.map<Uri, suspend () -> ImportResultaat> { uri -> { importer.importeer(uri) } }
        voerUit(if (fotos.isEmpty()) werk else werk + { importer.importeerFotos(fotos.map { Papierfoto(it.toString()) }, fotoTitel()) }, openen || fotos.isNotEmpty())
    }

    /** Zelf gemaakte foto's van papier; de foto's zelf zijn daarna niet meer nodig. */
    fun importeerPapier(fotos: List<Papierfoto>) = voerUit(listOf {
        importer.importeerFotos(fotos, fotoTitel()).also { Papier.ruimOp(app) }
    }, openen = true)

    fun importeerTekst(titel: String?, tekst: String) =
        voerUit(listOf { importer.importeerTekst(titel?.takeIf { it.isNotBlank() } ?: tekst.trim().lineSequence().first().take(60), tekst) }, openen = true)

    fun importeerMetWachtwoord(uri: Uri, wachtwoord: String) = voerUit(listOf { importer.importeer(uri, wachtwoord) }, openen = true)

    private fun fotoTitel() = app.getString(R.string.foto_titel, DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Locale.forLanguageTag("nl-NL")).format(Date()))

    private fun voerUit(werk: List<suspend () -> ImportResultaat>, openen: Boolean) {
        if (werk.isEmpty()) return
        // In een geopende map: het nieuwe document komt daar meteen in. Anders de hele lijst tonen, zodat je het ziet.
        val map = (_filter.value as? Filter.InMap)?.mapId
        if (map == null) _filter.value = Filter.Alles
        val vorige = bezigMet
        bezigMet = viewModelScope.launch {
            vorige?.join()
            _import.value = ImportStatus(bezig = true, klaar = 0, totaal = werk.size)
            val resultaten = werk.mapIndexed { i, importeer ->
                importeer().also {
                    if (map != null && it is ImportResultaat.Gelukt) repository.verplaatsNaarMap(it.documentId, map)
                    _import.update { s -> s.copy(klaar = i + 1) }
                }
            }
            val nieuw = (resultaten.singleOrNull() as? ImportResultaat.Gelukt)?.documentId ?: (resultaten.singleOrNull() as? ImportResultaat.AlAanwezig)?.documentId
            _import.value = ImportStatus(resultaten = resultaten, openen = nieuw.takeIf { openen && it != 0L })
        }
    }

    fun resultatenGetoond() = _import.update { it.copy(resultaten = null) }
    fun geopend() = _import.update { it.copy(openen = null) }

    fun zetSortering(nieuw: Sortering) {
        viewModelScope.launch { instellingen.zetSortering(nieuw) }
    }

    val lijstvorm: StateFlow<Lijstvorm> = instellingen.instellingen.map { it.lijstvorm }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Lijstvorm.REGELS)

    fun zetLijstvorm(vorm: Lijstvorm) {
        viewModelScope.launch { instellingen.zetLijstvorm(vorm) }
    }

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

        /** Het document dat het laatst geopend is, als dat na [vanaf] was. */
        fun verderLezen(lijst: List<DocumentWeergave>, vanaf: Long): DocumentWeergave? =
            lijst.maxByOrNull { it.document.laatstGeopendOp ?: 0 }?.takeIf { (it.document.laatstGeopendOp ?: 0) > vanaf }

        /** Filtert en zoekt op titel; de volgorde van [alle] blijft behouden. */
        fun filterLijst(alle: List<DocumentWeergave>, zoekterm: String, filter: Filter): List<DocumentWeergave> =
            alle.filter { w ->
                when (filter) {
                    Filter.Alles -> true
                    Filter.Favorieten -> w.document.favoriet
                    is Filter.InMap -> w.document.mapId == filter.mapId
                    is Filter.MetTag -> w.tags.any { it.id == filter.tagId }
                } && Zoeken.past(w.document.titel, zoekterm)
            }

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as DocuMindApp
                val c = app.container
                DocumentenViewModel(c.documentRepository, c.documentImporter, c.instellingenRepository, c.voorlezer, app)
            }
        }
    }
}
