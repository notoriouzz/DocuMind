package nl.documind.app.ui.documenten

import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import nl.documind.app.ui.Delen

import android.Manifest
import android.content.pm.PackageManager
import android.content.res.Resources
import androidx.core.content.ContextCompat
import androidx.compose.ui.platform.LocalContext
import nl.documind.app.work.TekstLeesWorker
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import nl.documind.app.R
import androidx.compose.material3.LocalTextStyle
import androidx.compose.foundation.text.TextAutoSize
import nl.documind.app.ui.metAfbreken
import nl.documind.app.data.ImportResultaat
import nl.documind.app.invoer.Bestandslezer
import nl.documind.app.data.Lijstvorm
import nl.documind.app.data.Sortering
import nl.documind.app.data.db.DocumentEntity
import nl.documind.app.data.db.MapEntity
import nl.documind.app.data.db.TagEntity
import nl.documind.app.ui.InstellingenKnop
import nl.documind.app.ui.RuimteVoorPil
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.style.TextOverflow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentenScherm(
    onOpen: (documentId: Long) -> Unit,
    onInstellingen: () -> Unit,
    /** true = de plus in de pil is ingedrukt: bestandskiezer openen en [onImportGestart] melden. */
    importVraag: Boolean = false,
    onImportGestart: () -> Unit = {},
    viewModel: DocumentenViewModel = viewModel(factory = DocumentenViewModel.Factory),
) {
    val documenten by viewModel.documenten.collectAsStateWithLifecycle()
    val import by viewModel.import.collectAsStateWithLifecycle()
    val sortering by viewModel.sortering.collectAsStateWithLifecycle()
    val mappen by viewModel.mappen.collectAsStateWithLifecycle()
    val tags by viewModel.tags.collectAsStateWithLifecycle()
    val melding by viewModel.melding.collectAsStateWithLifecycle()
    val lijstvorm by viewModel.lijstvorm.collectAsStateWithLifecycle()
    val zoekterm by viewModel.zoekterm.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val verderLezen by viewModel.verderLezen.collectAsStateWithLifecycle()
    var zoekOpen by rememberSaveable { mutableStateOf(false) }
    var beheren by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    var sorteerMenu by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // Selecteren: lang drukken op een document start het; leeg = niet aan het selecteren
    var selectie by rememberSaveable { mutableStateOf(emptyList<Long>()) }
    var selectieVerwijderen by rememberSaveable { mutableStateOf(false) }
    val selecteerModus = selectie.isNotEmpty()
    fun wissel(id: Long) { selectie = if (id in selectie) selectie - id else selectie + id }
    fun startSelectie(id: Long) { if (id !in selectie) selectie = selectie + id }
    // Verwijderde documenten uit de selectie halen
    LaunchedEffect(documenten) {
        val bestaand = documenten?.map { it.document.id }?.toSet() ?: return@LaunchedEffect
        if (selectie.any { it !in bestaand }) selectie = selectie.filter { it in bestaand }
    }
    // Terug-gebaar stopt eerst het selecteren
    BackHandler(enabled = selecteerModus) { selectie = emptyList() }

    val context = LocalContext.current

    // Android-bestandskiezer, meerdere tegelijk
    val kiezer = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        viewModel.importeer(uris)
    }
    // Toestemming voor de voortgangsmelding; daarna (ja of nee) gewoon de bestandskiezer openen
    val meldingToestemming = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        kiezer.launch(Bestandslezer.SOORTEN)
    }
    fun importeren() {
        val heeftToestemming = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (heeftToestemming) kiezer.launch(Bestandslezer.SOORTEN)
        else meldingToestemming.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    LaunchedEffect(importVraag) {
        if (importVraag) { onImportGestart(); importeren() }
    }

    // Naar het nieuwe document scrollen zodra het in de lijst staat; anders blijft het boven de rand verstopt
    val lijstStand = rememberLazyListState()
    var scrollNaar by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(scrollNaar, documenten) {
        val plek = documenten?.indexOfFirst { it.document.id == scrollNaar } ?: -1
        if (plek >= 0) { lijstStand.scrollToItem(plek); scrollNaar = null }
    }

    // Uitkomst van een import één keer tonen, en de nieuwe documenten laten lezen
    LaunchedEffect(import.resultaten) {
        val resultaten = import.resultaten ?: return@LaunchedEffect
        resultaten.filterIsInstance<ImportResultaat.Gelukt>().lastOrNull()?.let { scrollNaar = it.documentId; TekstLeesWorker.start(context) }
        snackbar.showSnackbar(importMelding(resources, resultaten), withDismissAction = true, duration = SnackbarDuration.Long)
        viewModel.resultatenGetoond()
    }
    // Melding onderaan; maar als het beheervenster open is, toont dat venster de melding zelf
    LaunchedEffect(melding, beheren) {
        val m = melding ?: return@LaunchedEffect
        if (beheren) return@LaunchedEffect
        snackbar.showSnackbar(resources.getString(m))
        viewModel.meldingGetoond()
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            if (selecteerModus) {
                TopAppBar(
                    title = { Text(pluralStringResource(R.plurals.aantal_geselecteerd, selectie.size, selectie.size)) },
                    navigationIcon = {
                        IconButton(onClick = { selectie = emptyList() }) {
                            Icon(painterResource(R.drawable.ic_sluiten), contentDescription = stringResource(R.string.selecteren_stoppen))
                        }
                    },
                    actions = {
                        IconButton(onClick = {
                            val gekozen = documenten.orEmpty().filter { it.document.id in selectie }.map { it.document }
                            scope.launch { Delen.pdfs(context, gekozen.map { viewModel.bestandVan(it) to it.titel }) }
                        }) {
                            Icon(painterResource(R.drawable.ic_delen), contentDescription = stringResource(R.string.geselecteerde_delen))
                        }
                        IconButton(onClick = { selectieVerwijderen = true }) {
                            Icon(
                                painterResource(R.drawable.ic_prullenbak), contentDescription = stringResource(R.string.geselecteerde_verwijderen),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
                )
            } else TopAppBar(
                title = { Text(stringResource(R.string.documenten), maxLines = 1, autoSize = TextAutoSize.StepBased(maxFontSize = LocalTextStyle.current.fontSize)) },
                actions = {
                    IconButton(onClick = { if (zoekOpen) viewModel.zoek(""); zoekOpen = !zoekOpen }) {
                        Icon(painterResource(R.drawable.ic_zoeken), contentDescription = stringResource(R.string.zoeken_op_titel))
                    }
                    Box {
                        IconButton(onClick = { sorteerMenu = true }) {
                            Icon(painterResource(R.drawable.ic_sorteren), contentDescription = stringResource(R.string.sorteren_en_weergave))
                        }
                        SorteerMenu(
                            sorteerMenu, sortering, lijstvorm,
                            onKies = { viewModel.zetSortering(it); sorteerMenu = false },
                            onLijstvorm = { viewModel.zetLijstvorm(it); sorteerMenu = false },
                            onSluit = { sorteerMenu = false },
                        )
                    }
                    IconButton(onClick = { beheren = true }) {
                        Icon(painterResource(R.drawable.ic_map), contentDescription = stringResource(R.string.mappen_en_tags_beheren))
                    }
                    InstellingenKnop(onInstellingen)
                }
            )
        },
        // Importeren gaat via de plus in de pil; meldingen staan boven de pil
        snackbarHost = { SnackbarHost(snackbar, Modifier.padding(bottom = RuimteVoorPil)) }
    ) { innerPadding ->
        Column(Modifier.padding(innerPadding).fillMaxSize()) {
            if (import.bezig) {
                Text(
                    stringResource(R.string.importeren_voortgang, import.klaar, import.totaal),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp))
            }
            if (zoekOpen) TitelZoekveld(zoekterm, viewModel::zoek)
            FilterRij(filter, mappen, tags, viewModel::kiesFilter)
            val zoektOfFiltert = zoekterm.isNotEmpty() || filter != Filter.Alles
            if (!zoektOfFiltert && !selecteerModus) verderLezen?.let { VerderLezenKaart(it.document) { onOpen(it.document.id) } }
            val lijst = documenten
            when {
                lijst == null -> Unit // nog aan het laden
                lijst.isEmpty() && zoektOfFiltert -> LegeTekst(stringResource(R.string.niets_gevonden))
                lijst.isEmpty() && !import.bezig -> LegeTekst(stringResource(R.string.documenten_leeg))
                lijstvorm == Lijstvorm.LIJST -> DocumentTabel(
                    lijst = lijst,
                    stand = lijstStand,
                    selecteerModus = selecteerModus,
                    geselecteerd = selectie.toSet(),
                    onOpen = onOpen,
                    onLangDrukken = ::startSelectie,
                    onWisselSelectie = ::wissel,
                    onOpnieuwLezen = { id -> viewModel.opnieuwLezen(id); TekstLeesWorker.start(context) },
                )
                else -> LazyColumn(
                    state = lijstStand,
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = RuimteVoorPil + 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(lijst, key = { it.document.id }) { w ->
                        val id = w.document.id
                        DocumentKaart(
                            w, mappen, tags, viewModel,
                            onOpen = { onOpen(id) },
                            selecteerModus = selecteerModus,
                            geselecteerd = id in selectie,
                            onLangDrukken = { startSelectie(id) },
                            onWisselSelectie = { wissel(id) },
                        )
                    }
                }
            }
        }
    }

    if (beheren) {
        BeheerDialoog(
            mappen = mappen, tags = tags,
            fout = melding?.let { resources.getString(it) },
            onNieuweMap = { viewModel.meldingGetoond(); viewModel.maakMap(it) },
            onHernoemMap = { id, naam -> viewModel.meldingGetoond(); viewModel.hernoemMap(id, naam) },
            onVerwijderMap = viewModel::verwijderMap,
            onVerwijderTag = viewModel::verwijderTag,
            onKlaar = { viewModel.meldingGetoond(); beheren = false }
        )
    }

    if (selectieVerwijderen && selecteerModus) {
        val teVerwijderen = documenten.orEmpty().filter { it.document.id in selectie }.map { it.document }
        BevestigDialoog(
            titel = pluralStringResource(R.plurals.documenten_verwijderen_titel, teVerwijderen.size, teVerwijderen.size),
            tekst = stringResource(R.string.documenten_verwijderen_uitleg),
            knop = stringResource(R.string.verwijderen),
            onBevestig = {
                viewModel.verwijderAlle(teVerwijderen)
                selectieVerwijderen = false
                selectie = emptyList()
            },
            onAnnuleer = { selectieVerwijderen = false }
        )
    }
}

@Composable
private fun TitelZoekveld(term: String, onZoek: (String) -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    OutlinedTextField(
        value = term,
        onValueChange = onZoek,
        singleLine = true,
        placeholder = { Text(stringResource(R.string.zoeken_op_titel)) },
        leadingIcon = { Icon(painterResource(R.drawable.ic_zoeken), contentDescription = null) },
        trailingIcon = {
            if (term.isNotEmpty()) IconButton(onClick = { onZoek("") }) {
                Icon(painterResource(R.drawable.ic_sluiten), contentDescription = stringResource(R.string.zoekterm_wissen))
            }
        },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).focusRequester(focus)
    )
}

/** Filters: Alles, Favorieten, mappen, tags (vroeger op het scherm Bibliotheek). */
@Composable
private fun FilterRij(filter: Filter, mappen: List<MapEntity>, tags: List<TagEntity>, onKies: (Filter) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item { FilterKnop(stringResource(R.string.alles), filter == Filter.Alles) { onKies(Filter.Alles) } }
        item { FilterKnop(stringResource(R.string.favorieten), filter == Filter.Favorieten, icoon = R.drawable.ic_ster) { onKies(Filter.Favorieten) } }
        items(mappen, key = { "m${it.id}" }) { m -> FilterKnop(m.naam, filter == Filter.InMap(m.id), icoon = R.drawable.ic_map) { onKies(Filter.InMap(m.id)) } }
        items(tags, key = { "t${it.id}" }) { t -> FilterKnop("#${t.naam}", filter == Filter.MetTag(t.id)) { onKies(Filter.MetTag(t.id)) } }
    }
}

/** Kaart bovenaan: verder lezen in het laatst geopende document, op de laatst gelezen pagina. */
@Composable
private fun VerderLezenKaart(document: DocumentEntity, onOpen: () -> Unit) {
    val pagina = (document.laatstePagina + 1).coerceIn(1, document.aantalPaginas.coerceAtLeast(1))
    ElevatedCard(
        onClick = onOpen,
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(R.string.verder_lezen), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Text(document.titel, style = MaterialTheme.typography.titleMedium.metAfbreken(), maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Text(
                stringResource(R.string.pagina_van, pagina, document.aantalPaginas),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            LinearProgressIndicator(
                progress = { pagina.toFloat() / document.aantalPaginas.coerceAtLeast(1) },
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
            )
        }
    }
}

@Composable
private fun SorteerMenu(
    open: Boolean, huidig: Sortering, lijstvorm: Lijstvorm,
    onKies: (Sortering) -> Unit, onLijstvorm: (Lijstvorm) -> Unit, onSluit: () -> Unit,
) {
    DropdownMenu(expanded = open, onDismissRequest = onSluit) {
        listOf(
            Sortering.NIEUWSTE to R.string.sorteren_nieuwste,
            Sortering.TITEL to R.string.sorteren_titel,
            Sortering.LAATST_GEOPEND to R.string.sorteren_laatst_geopend,
        ).forEach { (keuze, tekst) ->
            DropdownMenuItem(
                text = { Text(stringResource(tekst)) },
                leadingIcon = { RadioButton(selected = keuze == huidig, onClick = null) },
                onClick = { onKies(keuze) }
            )
        }
        HorizontalDivider()
        // Weergave: kaarten of lijst
        listOf(Lijstvorm.KAARTEN to R.string.weergave_kaarten, Lijstvorm.LIJST to R.string.weergave_lijst).forEach { (vorm, tekst) ->
            DropdownMenuItem(
                text = { Text(stringResource(tekst)) },
                leadingIcon = { RadioButton(selected = vorm == lijstvorm, onClick = null) },
                onClick = { onLijstvorm(vorm) }
            )
        }
    }
}

/** Gecentreerde uitlegtekst voor een lege lijst. */
@Composable
fun LegeTekst(tekst: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(tekst, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

/** Maakt één leesbare melding van de importresultaten. */
private fun importMelding(r: Resources, resultaten: List<ImportResultaat>): String {
    val regels = mutableListOf<String>()
    val gelukt = resultaten.count { it is ImportResultaat.Gelukt }
    if (gelukt > 0) regels += r.getQuantityString(R.plurals.import_gelukt, gelukt, gelukt)
    resultaten.filterIsInstance<ImportResultaat.AlAanwezig>().forEach {
        regels += r.getString(R.string.import_al_aanwezig, it.bestaandeTitel)
    }
    resultaten.filterIsInstance<ImportResultaat.Mislukt>().forEach {
        val reden = r.getString(
            when (it.reden) {
                ImportResultaat.Reden.BEVEILIGD -> R.string.import_reden_beveiligd
                ImportResultaat.Reden.ONLEESBAAR -> R.string.import_reden_onleesbaar
                ImportResultaat.Reden.GEEN_RUIMTE -> R.string.import_reden_geen_ruimte
                ImportResultaat.Reden.NIET_TE_OPENEN -> R.string.import_reden_niet_te_openen
            }
        )
        regels += r.getString(R.string.import_mislukt, it.naam, reden)
    }
    return regels.joinToString("\n")
}
