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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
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
import nl.documind.app.data.ImportResultaat
import nl.documind.app.data.Lijstvorm
import nl.documind.app.data.Sortering

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentenScherm(
    onTerug: () -> Unit,
    onOpen: (documentId: Long) -> Unit,
    onZoeken: () -> Unit,
    viewModel: DocumentenViewModel = viewModel(factory = DocumentenViewModel.Factory),
) {
    val documenten by viewModel.documenten.collectAsStateWithLifecycle()
    val import by viewModel.import.collectAsStateWithLifecycle()
    val sortering by viewModel.sortering.collectAsStateWithLifecycle()
    val mappen by viewModel.mappen.collectAsStateWithLifecycle()
    val tags by viewModel.tags.collectAsStateWithLifecycle()
    val melding by viewModel.melding.collectAsStateWithLifecycle()
    val lijstvorm by viewModel.lijstvorm.collectAsStateWithLifecycle()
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

    // Android-bestandskiezer, alleen PDF's, meerdere tegelijk
    val kiezer = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        viewModel.importeer(uris)
    }
    // Toestemming voor de voortgangsmelding; daarna (ja of nee) gewoon de bestandskiezer openen
    val meldingToestemming = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        kiezer.launch(arrayOf("application/pdf"))
    }
    fun importeren() {
        val heeftToestemming = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (heeftToestemming) kiezer.launch(arrayOf("application/pdf"))
        else meldingToestemming.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    // Uitkomst van een import één keer tonen, en de nieuwe documenten laten lezen
    LaunchedEffect(import.resultaten) {
        val resultaten = import.resultaten ?: return@LaunchedEffect
        if (resultaten.any { it is ImportResultaat.Gelukt }) TekstLeesWorker.start(context)
        snackbar.showSnackbar(importMelding(resources, resultaten), withDismissAction = true, duration = SnackbarDuration.Long)
        viewModel.resultatenGetoond()
    }
    LaunchedEffect(melding) {
        val m = melding ?: return@LaunchedEffect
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
                title = { Text(stringResource(R.string.documenten)) },
                navigationIcon = {
                    IconButton(onClick = onTerug) {
                        Icon(painterResource(R.drawable.ic_terug), contentDescription = stringResource(R.string.terug))
                    }
                },
                actions = {
                    IconButton(onClick = onZoeken) {
                        Icon(painterResource(R.drawable.ic_zoeken), contentDescription = stringResource(R.string.zoeken_in_documenten))
                    }
                    // Wisselen tussen kaarten en lijst; het pictogram toont de weergave waar je naartoe gaat
                    if (lijstvorm == Lijstvorm.KAARTEN) {
                        IconButton(onClick = { viewModel.zetLijstvorm(Lijstvorm.LIJST) }) {
                            Icon(painterResource(R.drawable.ic_weergave_lijst), contentDescription = stringResource(R.string.als_lijst))
                        }
                    } else {
                        IconButton(onClick = { viewModel.zetLijstvorm(Lijstvorm.KAARTEN) }) {
                            Icon(painterResource(R.drawable.ic_weergave_kaarten), contentDescription = stringResource(R.string.als_kaarten))
                        }
                    }
                    Box {
                        IconButton(onClick = { sorteerMenu = true }) {
                            Icon(painterResource(R.drawable.ic_sorteren), contentDescription = stringResource(R.string.sorteren))
                        }
                        SorteerMenu(sorteerMenu, sortering, onKies = { viewModel.zetSortering(it); sorteerMenu = false }, onSluit = { sorteerMenu = false })
                    }
                }
            )
        },
        floatingActionButton = {
            if (!import.bezig && !selecteerModus) {
                ExtendedFloatingActionButton(
                    onClick = ::importeren,
                    icon = { Icon(painterResource(R.drawable.ic_toevoegen), contentDescription = null) },
                    text = { Text(stringResource(R.string.pdf_importeren)) }
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) }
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
            val lijst = documenten
            when {
                lijst == null -> Unit // nog aan het laden
                lijst.isEmpty() && !import.bezig -> LegeTekst(stringResource(R.string.documenten_leeg))
                lijstvorm == Lijstvorm.LIJST -> DocumentTabel(
                    lijst = lijst,
                    selecteerModus = selecteerModus,
                    geselecteerd = selectie.toSet(),
                    onOpen = onOpen,
                    onLangDrukken = ::startSelectie,
                    onWisselSelectie = ::wissel,
                    onOpnieuwLezen = { id -> viewModel.opnieuwLezen(id); TekstLeesWorker.start(context) },
                )
                else -> LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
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
private fun SorteerMenu(open: Boolean, huidig: Sortering, onKies: (Sortering) -> Unit, onSluit: () -> Unit) {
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
