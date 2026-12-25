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
import androidx.compose.foundation.lazy.LazyListState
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
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import nl.documind.app.R
import androidx.compose.material3.LocalTextStyle
import androidx.compose.foundation.text.TextAutoSize
import nl.documind.app.VanBuiten
import nl.documind.app.ui.metAfbreken
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import nl.documind.app.data.ImportResultaat
import nl.documind.app.invoer.Bestandslezer
import nl.documind.app.data.Lijstvorm
import nl.documind.app.data.Sortering
import nl.documind.app.data.db.DocumentEntity
import androidx.compose.material3.FilterChip
import nl.documind.app.data.db.VerwerkStatus
import nl.documind.app.ui.Kopje
import nl.documind.app.ui.Regel
import nl.documind.app.ui.Uitgelicht
import nl.documind.app.ui.groteLetters
import nl.documind.app.ui.RuimteVoorPil
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.style.TextOverflow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentenScherm(
    onOpen: (documentId: Long) -> Unit,
    /** true = de plus in de pil is ingedrukt: vragen wat je wilt toevoegen en [onImportGestart] melden. */
    importVraag: Boolean = false,
    onImportGestart: () -> Unit = {},
    /** Uit een andere app ("Delen" of "Openen met"): importeren en [onOntvangen] melden. */
    vanBuiten: VanBuiten? = null,
    onOntvangen: () -> Unit = {},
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
    val leestVoor by viewModel.leestVoor.collectAsStateWithLifecycle()
    var zoekOpen by rememberSaveable { mutableStateOf(false) }
    var beheren by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    var menu by remember { mutableStateOf(false) }
    var nieuweMap by rememberSaveable { mutableStateOf(false) }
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
    BackHandler(enabled = filter != Filter.Alles && !selecteerModus) { viewModel.kiesFilter(Filter.Alles) }

    val context = LocalContext.current

    // Android-bestandskiezer, meerdere tegelijk
    val kiezer = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        viewModel.importeer(uris)
    }
    val fotografeer = rememberPapier(onKlaar = viewModel::importeerPapier) { scope.launch { snackbar.showSnackbar(resources.getString(R.string.geen_camera)) } }
    var toevoegen by rememberSaveable { mutableStateOf(false) }
    var metCamera by rememberSaveable { mutableStateOf(false) }
    fun verder() = if (metCamera) fotografeer() else kiezer.launch(Bestandslezer.SOORTEN)
    // Toestemming voor de voortgangsmelding; daarna (ja of nee) gewoon verder
    val meldingToestemming = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { verder() }
    fun voegToe(camera: Boolean) {
        toevoegen = false
        metCamera = camera
        val heeftToestemming = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (heeftToestemming) verder() else meldingToestemming.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    LaunchedEffect(importVraag) {
        if (importVraag) { onImportGestart(); toevoegen = true }
    }
    LaunchedEffect(vanBuiten) {
        val v = vanBuiten ?: return@LaunchedEffect
        when {
            v.bestanden.isNotEmpty() -> viewModel.importeer(v.bestanden, openen = true)
            v.alleenLink -> scope.launch { snackbar.showSnackbar(resources.getString(R.string.alleen_link), withDismissAction = true, duration = SnackbarDuration.Long) }
            v.tekst != null -> viewModel.importeerTekst(v.titel, v.tekst)
        }
        onOntvangen()
    }
    /** Een PDF met een wachtwoord erop; de gebruiker mag het wachtwoord typen. */
    var beveiligd by remember { mutableStateOf<ImportResultaat.Mislukt?>(null) }
    var wachtwoordFout by remember { mutableStateOf(false) }

    // Naar het nieuwe document scrollen zodra het in de lijst staat; anders blijft het boven de rand verstopt
    // Een map openen begint bovenaan
    val lijstStand = rememberSaveable(filter, saver = LazyListState.Saver) { LazyListState() }
    var scrollNaar by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(scrollNaar, documenten) {
        val plek = documenten?.indexOfFirst { it.document.id == scrollNaar } ?: -1
        if (plek >= 0) { lijstStand.scrollToItem(plek + 1); scrollNaar = null }
    }

    // Uitkomst van een import één keer tonen, en de nieuwe documenten laten lezen
    LaunchedEffect(import.resultaten) {
        val resultaten = import.resultaten ?: return@LaunchedEffect
        resultaten.filterIsInstance<ImportResultaat.Gelukt>().lastOrNull()?.let { scrollNaar = it.documentId; wachtwoordFout = false; TekstLeesWorker.start(context) }
        import.openen?.let { viewModel.resultatenGetoond(); viewModel.geopend(); onOpen(it); return@LaunchedEffect }
        beveiligd = resultaten.filterIsInstance<ImportResultaat.Mislukt>().firstOrNull { it.metWachtwoord != null }
        val melding = importMelding(resources, resultaten.filter { it != beveiligd })
        if (melding.isNotEmpty()) snackbar.showSnackbar(melding, withDismissAction = true, duration = SnackbarDuration.Long)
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
                title = {
                    val titel = when (val f = filter) {
                        Filter.Alles -> stringResource(R.string.documenten)
                        Filter.Favorieten -> stringResource(R.string.favorieten)
                        is Filter.InMap -> mappen.find { it.id == f.mapId }?.naam.orEmpty()
                        is Filter.MetTag -> "#" + tags.find { it.id == f.tagId }?.naam.orEmpty()
                    }
                    Text(titel, maxLines = 1, autoSize = TextAutoSize.StepBased(maxFontSize = LocalTextStyle.current.fontSize), overflow = TextOverflow.Ellipsis)
                },
                navigationIcon = {
                    if (filter != Filter.Alles) IconButton(onClick = { viewModel.kiesFilter(Filter.Alles) }) {
                        Icon(painterResource(R.drawable.ic_terug), contentDescription = stringResource(R.string.terug))
                    }
                },
                actions = {
                    IconButton(onClick = { if (zoekOpen) viewModel.zoek(""); zoekOpen = !zoekOpen }) {
                        Icon(painterResource(R.drawable.ic_zoeken), contentDescription = stringResource(R.string.zoeken_op_titel))
                    }
                    Box {
                        IconButton(onClick = { menu = true }) {
                            Icon(painterResource(R.drawable.ic_meer), contentDescription = stringResource(R.string.menu))
                        }
                        Schermmenu(
                            menu, sortering, lijstvorm,
                            onKies = { viewModel.zetSortering(it); menu = false },
                            onLijstvorm = { viewModel.zetLijstvorm(it); menu = false },
                            onBeheren = { menu = false; beheren = true },
                            onSluit = { menu = false },
                        )
                    }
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
            val zoektOfFiltert = zoekterm.isNotEmpty() || filter != Filter.Alles
            val lijst = documenten
            val groot = groteLetters()
            when {
                lijst == null -> Unit // nog aan het laden
                lijst.isEmpty() && zoekterm.isEmpty() && filter is Filter.InMap -> LegeTekst(stringResource(R.string.map_leeg))
                lijst.isEmpty() && zoektOfFiltert -> LegeTekst(stringResource(R.string.niets_gevonden))
                lijst.isEmpty() -> if (!import.bezig) LegeTekst(stringResource(R.string.documenten_leeg))
                else -> LazyColumn(state = lijstStand, contentPadding = PaddingValues(bottom = RuimteVoorPil + 8.dp)) {
                    // Altijd één item, zodat het eerste document steeds op plek 1 staat
                    item(key = "boven") {
                        Column {
                            if (!zoektOfFiltert && !selecteerModus) {
                                verderLezen?.document?.let { d ->
                                    VerderLezen(d, speelt = leestVoor == d.id, onOpen = { onOpen(d.id) }, onVoorlezen = { viewModel.wisselVoorlezen(d) }, onWeg = {
                                        viewModel.verbergVerderLezen()
                                        scope.launch {
                                            val keuze = snackbar.showSnackbar(
                                                resources.getString(R.string.verder_lezen_weg), resources.getString(R.string.ongedaan_maken), duration = SnackbarDuration.Long,
                                            )
                                            if (keuze == SnackbarResult.ActionPerformed) viewModel.toonVerderLezen()
                                        }
                                    })
                                }
                                Kopje(stringResource(R.string.mappen), knop = stringResource(R.string.nieuwe_map)) { nieuweMap = true }
                                val favorieten = lijst.count { it.document.favoriet }
                                if (favorieten > 0) MapRegel(R.drawable.ic_ster, stringResource(R.string.favorieten), favorieten) { viewModel.kiesFilter(Filter.Favorieten) }
                                mappen.forEach { m ->
                                    MapRegel(R.drawable.ic_map, m.naam, lijst.count { it.document.mapId == m.id }) { viewModel.kiesFilter(Filter.InMap(m.id)) }
                                }
                                if (tags.isNotEmpty()) LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(tags, key = { it.id }) { t ->
                                        FilterChip(selected = false, onClick = { viewModel.kiesFilter(Filter.MetTag(t.id)) }, label = { Text("#${t.naam}") })
                                    }
                                }
                                Kopje(stringResource(R.string.alle_documenten))
                            } else Kopje(pluralStringResource(R.plurals.aantal_documenten, lijst.size, lijst.size))
                        }
                    }
                    if (lijstvorm == Lijstvorm.LIJST) documentTabel(
                        lijst = lijst,
                        groot = groot,
                        selecteerModus = selecteerModus,
                        geselecteerd = selectie.toSet(),
                        onOpen = onOpen,
                        onLangDrukken = ::startSelectie,
                        onWisselSelectie = ::wissel,
                        onOpnieuwLezen = { id -> viewModel.opnieuwLezen(id); TekstLeesWorker.start(context) },
                    ) else items(lijst, key = { it.document.id }) { w ->
                        val id = w.document.id
                        DocumentRegel(
                            if (filter is Filter.InMap) w.copy(mapNaam = null) else w, // staat al bovenaan
                            mappen, tags, viewModel,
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

    if (toevoegen) ModalBottomSheet(onDismissRequest = { toevoegen = false }) {
        Regel(R.drawable.ic_onderdeel_documenten, stringResource(R.string.bestand_kiezen), uitleg = stringResource(R.string.bestand_kiezen_uitleg)) { voegToe(camera = false) }
        Regel(R.drawable.ic_camera, stringResource(R.string.papier_fotograferen), uitleg = stringResource(R.string.papier_fotograferen_uitleg)) { voegToe(camera = true) }
        Spacer(Modifier.height(24.dp))
    }

    beveiligd?.let { b ->
        WachtwoordDialoog(
            b.naam, wachtwoordFout,
            onOpen = { beveiligd = null; wachtwoordFout = true; viewModel.importeerMetWachtwoord(b.metWachtwoord!!, it) },
            onAnnuleer = { beveiligd = null; wachtwoordFout = false },
        )
    }

    if (nieuweMap) NaamDialoog(
        stringResource(R.string.nieuwe_map), stringResource(R.string.naam), "",
        onBevestig = { viewModel.maakMap(it); nieuweMap = false }, onAnnuleer = { nieuweMap = false }
    )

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
private fun WachtwoordDialoog(naam: String, fout: Boolean, onOpen: (String) -> Unit, onAnnuleer: () -> Unit) {
    var wachtwoord by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onAnnuleer,
        title = { Text(stringResource(R.string.wachtwoord_titel)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.wachtwoord_uitleg, naam))
                OutlinedTextField(
                    value = wachtwoord, onValueChange = { wachtwoord = it }, singleLine = true, isError = fout,
                    label = { Text(stringResource(R.string.wachtwoord)) },
                    supportingText = if (fout) { { Text(stringResource(R.string.wachtwoord_fout)) } } else null,
                    visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                )
            }
        },
        confirmButton = { TextButton(onClick = { onOpen(wachtwoord) }, enabled = wachtwoord.isNotEmpty()) { Text(stringResource(R.string.openen)) } },
        dismissButton = { TextButton(onClick = onAnnuleer) { Text(stringResource(R.string.annuleren)) } },
    )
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

@Composable
private fun MapRegel(icoon: Int, naam: String, aantal: Int, onOpen: () -> Unit) =
    Regel(icoon, naam, aantal, pluralStringResource(R.plurals.aantal_documenten, aantal, aantal), onClick = onOpen)

/** Bovenaan: het laatst geopende document, op de laatst gelezen pagina; met de ronde knop leest de stem daar verder. */
@Composable
private fun VerderLezen(document: DocumentEntity, speelt: Boolean, onOpen: () -> Unit, onVoorlezen: () -> Unit, onWeg: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val pagina = (document.laatstePagina + 1).coerceIn(1, document.aantalPaginas.coerceAtLeast(1))
    Box { Uitgelicht(
        onClick = onOpen,
        onLang = { menu = true },
        langNaam = stringResource(R.string.verder_lezen_verbergen),
        knopIcoon = if (speelt) R.drawable.ic_pauze else R.drawable.ic_luisteren,
        knopNaam = stringResource(if (speelt) R.string.pauzeren else R.string.voorlezen),
        onKnop = onVoorlezen,
        metKnop = document.verwerkStatus == VerwerkStatus.KLAAR.name, // eerst moet de tekst gelezen zijn
    ) {
        Text(stringResource(R.string.verder_lezen), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(document.titel, style = MaterialTheme.typography.titleMedium.metAfbreken(), maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(
            stringResource(R.string.pagina_van, pagina, document.aantalPaginas),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        LinearProgressIndicator(
            progress = { pagina.toFloat() / document.aantalPaginas.coerceAtLeast(1) },
            trackColor = MaterialTheme.colorScheme.outlineVariant,
            gapSize = 0.dp, drawStopIndicator = {},
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
        )
    }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, offset = DpOffset(24.dp, 0.dp)) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.verder_lezen_verbergen)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_sluiten), contentDescription = null) },
                onClick = { menu = false; onWeg() },
            )
        }
    }
}

/** Het menu ⋮ bovenaan: volgorde, weergave, mappen en tags beheren. */
@Composable
private fun Schermmenu(
    open: Boolean, huidig: Sortering, lijstvorm: Lijstvorm,
    onKies: (Sortering) -> Unit, onLijstvorm: (Lijstvorm) -> Unit, onBeheren: () -> Unit, onSluit: () -> Unit,
) {
    @Composable
    fun Keuze(tekst: Int, gekozen: Boolean, onClick: () -> Unit) = DropdownMenuItem(
        text = { Text(stringResource(tekst)) }, leadingIcon = { RadioButton(selected = gekozen, onClick = null) }, onClick = onClick
    )

    @Composable
    fun Actie(tekst: Int, icoon: Int, onClick: () -> Unit) = DropdownMenuItem(
        text = { Text(stringResource(tekst)) }, leadingIcon = { Icon(painterResource(icoon), contentDescription = null) }, onClick = onClick
    )
    DropdownMenu(expanded = open, onDismissRequest = onSluit) {
        Keuze(R.string.sorteren_nieuwste, huidig == Sortering.NIEUWSTE) { onKies(Sortering.NIEUWSTE) }
        Keuze(R.string.sorteren_titel, huidig == Sortering.TITEL) { onKies(Sortering.TITEL) }
        Keuze(R.string.sorteren_laatst_geopend, huidig == Sortering.LAATST_GEOPEND) { onKies(Sortering.LAATST_GEOPEND) }
        HorizontalDivider()
        Keuze(R.string.weergave_regels, lijstvorm == Lijstvorm.REGELS) { onLijstvorm(Lijstvorm.REGELS) }
        Keuze(R.string.weergave_kolommen, lijstvorm == Lijstvorm.LIJST) { onLijstvorm(Lijstvorm.LIJST) }
        HorizontalDivider()
        Actie(R.string.mappen_en_tags_beheren, R.drawable.ic_map, onBeheren)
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
