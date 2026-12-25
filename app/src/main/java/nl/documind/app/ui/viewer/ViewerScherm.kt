package nl.documind.app.ui.viewer

import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.Column
import android.graphics.Bitmap
import nl.documind.app.ui.Delen
import android.graphics.RectF
import android.util.Size
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ModalBottomSheet
import nl.documind.app.data.db.KopEntity
import androidx.compose.foundation.Image
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.produceState
import androidx.compose.runtime.CompositionLocalProvider
import nl.documind.app.data.LeesKleur
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import nl.documind.app.R
import nl.documind.app.data.ZoekVraag
import androidx.compose.ui.text.style.TextOverflow
import nl.documind.app.pdf.PdfLezer

private const val MAX_ZOOM = 4f

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViewerScherm(
    onTerug: () -> Unit,
    onVraagAi: (documentId: Long) -> Unit,
    onVraagPagina: (documentId: Long, pagina: Int) -> Unit,
    onSamenvatting: (documentId: Long) -> Unit,
    onFlashcards: (documentId: Long) -> Unit,
    viewModel: ViewerViewModel = viewModel(factory = ViewerViewModel.Factory),
) {
    val status by viewModel.status.collectAsStateWithLifecycle()
    val klaar = status as? ViewerStatus.Klaar

    // Leesmodus: paginakleur, tekstweergave en lettergrootte
    val lees by viewModel.leesInstellingen.collectAsStateWithLifecycle()
    var menuOpen by remember { mutableStateOf(false) }

    // Bladwijzers, notities, markeerwoorden
    val bladwijzers by viewModel.bladwijzers.collectAsStateWithLifecycle()
    val notitieLijst by viewModel.notitieLijst.collectAsStateWithLifecycle()
    val markeerwoorden by viewModel.markeerwoorden.collectAsStateWithLifecycle()
    var notitieBewerken by remember { mutableStateOf<NotitieBewerking?>(null) }
    var overzichtOpen by rememberSaveable { mutableStateOf(false) }
    var markerenOpen by rememberSaveable { mutableStateOf(false) }

    // Twee lijsten (PDF-pagina's en tekst), elk met één item per pagina; "actieveLijst" is wat je nu ziet
    val pdfLijst = rememberLazyListState()
    val tekstLijst = rememberLazyListState()
    val actieveLijst = if (lees.tekstWeergave) tekstLijst else pdfLijst
    // Begint bij de laatst gelezen pagina (alleen de eerste keer)
    var startGezet by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(klaar) {
        if (klaar != null && !startGezet) {
            actieveLijst.scrollToItem(klaar.startPagina)
            startGezet = true
        }
    }
    // Huidige pagina = de pagina in het midden van het scherm (dan klopt het ook bij de laatste pagina)
    val huidigePagina by remember(actieveLijst) { derivedStateOf { paginaInHetMidden(actieveLijst) } }
    // Wisselen tussen PDF en tekst: dezelfde pagina in beeld houden
    var vorigeModus by remember { mutableStateOf(lees.tekstWeergave) }
    LaunchedEffect(lees.tekstWeergave) {
        if (vorigeModus != lees.tekstWeergave && startGezet) {
            val van = if (vorigeModus) tekstLijst else pdfLijst
            actieveLijst.scrollToItem(paginaInHetMidden(van))
        }
        vorigeModus = lees.tekstWeergave
    }

    // Leespositie bewaren zodra de gebruiker even stil blijft op een pagina
    LaunchedEffect(klaar != null, actieveLijst) {
        if (klaar == null) return@LaunchedEffect
        @OptIn(FlowPreview::class)
        snapshotFlow { paginaInHetMidden(actieveLijst) }.distinctUntilChanged().debounce(600).collect { viewModel.bewaarPositie(it) }
    }

    var gaNaarOpen by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val resources = androidx.compose.ui.platform.LocalResources.current

    // Zoeken binnen het document
    val zoekterm by viewModel.zoekterm.collectAsStateWithLifecycle()
    val trefferPaginas by viewModel.trefferPaginas.collectAsStateWithLifecycle()
    var zoekbalk by rememberSaveable { mutableStateOf(viewModel.zoekterm.value.isNotBlank()) }
    // Inhoudsopgave
    val koppen by viewModel.koppen.collectAsStateWithLifecycle()
    var inhoudOpen by rememberSaveable { mutableStateOf(false) }

    // Voorlezen: de pagina die voorgelezen wordt, komt vanzelf in beeld
    val voorlezen by viewModel.voorlezen.collectAsStateWithLifecycle()
    val voorleesVlakken by viewModel.voorleesVlakken.collectAsStateWithLifecycle()
    // Zelf op een zin getikt: die staat al in beeld, dus niet naar het begin van die pagina springen
    var getiktePagina by remember { mutableIntStateOf(-1) }
    LaunchedEffect(actieveLijst) {
        // De eerste waarde overslaan: dan sta je al op de pagina die je zelf opende
        snapshotFlow { voorlezen.pagina }.drop(1).collect { p ->
            val getikt = p == getiktePagina
            getiktePagina = -1
            if (voorlezen.bezig && !getikt && p >= 0 && p != paginaInHetMidden(actieveLijst)) actieveLijst.animateScrollToItem(p)
        }
    }
    BackHandler(enabled = zoekbalk) { zoekbalk = false; viewModel.zoek("") }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            if (zoekbalk && klaar != null) ZoekBalk(
                term = zoekterm,
                onTerm = viewModel::zoek,
                treffers = trefferPaginas,
                huidig = huidigePagina,
                onGa = { pagina -> scope.launch { actieveLijst.scrollToItem(pagina) } },
                onSluit = { zoekbalk = false; viewModel.zoek("") },
            ) else TopAppBar(
                title = {
                    if (klaar != null) {
                        TextButton(onClick = { gaNaarOpen = true }) {
                            Text(
                                stringResource(R.string.pagina_kort, huidigePagina + 1, klaar.maten.size),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onTerug) {
                        Icon(painterResource(R.drawable.ic_terug), contentDescription = stringResource(R.string.terug))
                    }
                },
                actions = {
                    if (klaar != null) {
                        IconButton(onClick = { viewModel.startVoorlezen(huidigePagina) }) {
                            Icon(painterResource(R.drawable.ic_luisteren), contentDescription = stringResource(R.string.voorlezen))
                        }
                        IconButton(onClick = { inhoudOpen = true }) {
                            Icon(painterResource(R.drawable.ic_inhoud), contentDescription = stringResource(R.string.inhoud))
                        }
                        IconButton(onClick = { zoekbalk = true }) {
                            Icon(painterResource(R.drawable.ic_zoeken), contentDescription = stringResource(R.string.zoeken_in_document))
                        }
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(painterResource(R.drawable.ic_meer), contentDescription = stringResource(R.string.leesmodus))
                            }
                            LeesMenu(
                                open = menuOpen,
                                lees = lees,
                                onKleur = { viewModel.zetLeesKleur(it); menuOpen = false },
                                onTekstWeergave = { viewModel.zetTekstWeergave(it); menuOpen = false },
                                onGrootte = viewModel::veranderTekstGrootte,
                                onSluit = { menuOpen = false },
                                bladwijzerAan = huidigePagina in bladwijzers,
                                onBladwijzer = { viewModel.zetBladwijzer(huidigePagina, huidigePagina !in bladwijzers); menuOpen = false },
                                onNotitie = { notitieBewerken = NotitieBewerking(huidigePagina, null, ""); menuOpen = false },
                                onOverzicht = { overzichtOpen = true; menuOpen = false },
                                onMarkeren = { markerenOpen = true; menuOpen = false },
                                onDelen = {
                                    menuOpen = false
                                    scope.launch { viewModel.teDelen()?.let { Delen.pdfs(context, listOf(it)) } }
                                },
                                // Voorlezen op pauze: anders hoort de microfoon van het gesprek de stem
                                onVraagAi = { menuOpen = false; viewModel.pauzeerVoorlezen(); onVraagAi(viewModel.documentId) },
                                onVraagPagina = { menuOpen = false; viewModel.pauzeerVoorlezen(); onVraagPagina(viewModel.documentId, huidigePagina) },
                                onSamenvatting = { menuOpen = false; onSamenvatting(viewModel.documentId) },
                                onFlashcards = { menuOpen = false; onFlashcards(viewModel.documentId) },
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (voorlezen.bezig || voorlezen.stand == VoorleesStatus.Stand.KLAAR) {
                VoorleesBalk(
                    status = voorlezen,
                    onAfspelen = { if (voorlezen.stand == VoorleesStatus.Stand.GEPAUZEERD) viewModel.hervatVoorlezen() else viewModel.startVoorlezen(huidigePagina) },
                    onPauze = viewModel::pauzeerVoorlezen,
                    onSpring = viewModel::springVoorlezen,
                    onSnelheid = viewModel::zetVoorleesSnelheid,
                    onTimer = viewModel::zetVoorleesTimer,
                    onStop = viewModel::stopVoorlezen,
                )
            }
        }
    ) { innerPadding ->
        // Rond de pagina's: bij beige/nacht een passende, iets donkerdere rand
        val rand = when (lees.leesKleur) {
            LeesKleur.NORMAAL -> MaterialTheme.colorScheme.surfaceContainerHigh
            LeesKleur.BEIGE -> Color(0xFFE2D7BE)
            LeesKleur.NACHT -> Color(0xFF0E0E0D)
        }
        CompositionLocalProvider(LocalLeesKleur provides lees.leesKleur) { Box(
            Modifier.padding(innerPadding).fillMaxSize().background(rand),
            contentAlignment = Alignment.Center
        ) {
            when (val s = status) {
                ViewerStatus.Laden -> CircularProgressIndicator()
                is ViewerStatus.Fout -> Text(
                    stringResource(
                        when (s.reden) {
                            ViewerStatus.Reden.NIET_GEVONDEN -> R.string.viewer_fout_niet_gevonden
                            ViewerStatus.Reden.BESTAND_WEG -> R.string.viewer_fout_bestand_weg
                            ViewerStatus.Reden.ONLEESBAAR -> R.string.import_reden_onleesbaar
                        }
                    ),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(32.dp)
                )
                is ViewerStatus.Klaar -> if (lees.tekstWeergave) TekstWeergave(
                    aantal = s.maten.size,
                    lijst = tekstLijst,
                    grootte = lees.tekstGrootte,
                    laad = viewModel::paginaTekst,
                    voorleesPagina = voorlezen.pagina,
                    voorleesZin = voorlezen.zin,
                    voorleesWoord = voorlezen.woord,
                    markeerwoorden = markeerwoorden,
                    zoekwoorden = if (zoekbalk) ZoekVraag.woorden(zoekterm) else emptyList(),
                    onTik = if (voorlezen.bezig) ({ p, woord -> getiktePagina = p; viewModel.startVoorlezen(p, woord) }) else null,
                ) else Paginas(
                    s.maten, pdfLijst, laad = viewModel::pagina,
                    // Markeren alleen op pagina's met een treffer
                    markeringen = { index ->
                        viewModel.markeringen(index, zoekbalk && index in trefferPaginas, zoekterm, markeerwoorden)
                    },
                    markeerSleutel = (if (zoekbalk) "$zoekterm|${trefferPaginas.size}" else "") + "|" + markeerwoorden.joinToString { "${it.woord}:${it.kleur}" },
                    bladwijzers = bladwijzers,
                    notitiePaginas = notitieLijst.map { it.paginaNr }.toSet(),
                    voorleesVlakken = voorleesVlakken,
                    onTik = if (voorlezen.bezig) ({ p, x, y -> getiktePagina = p; viewModel.leesVanaf(p, x, y) }) else null,
                )
            }
        } }
    }

    if (voorlezen.stand == VoorleesStatus.Stand.GEEN_PROGRAMMA || voorlezen.stand == VoorleesStatus.Stand.GEEN_STEM) {
        GeenVoorleesprogrammaDialoog(
            geenStem = voorlezen.stand == VoorleesStatus.Stand.GEEN_STEM,
            onSluit = viewModel::stopVoorlezen,
        )
    }

    notitieBewerken?.let { b ->
        NotitieDialoog(
            pagina = b.pagina, begin = b.tekst, bestaand = b.id != null,
            onOpslaan = { tekst ->
                if (b.id == null) viewModel.voegNotitieToe(b.pagina, tekst) else viewModel.werkNotitieBij(b.id, tekst)
                notitieBewerken = null
            },
            onVerwijder = { b.id?.let(viewModel::verwijderNotitie); notitieBewerken = null },
            onAnnuleer = { notitieBewerken = null },
        )
    }
    if (overzichtOpen) {
        NotitiesPaneel(
            bladwijzers = bladwijzers,
            notities = notitieLijst,
            onGa = { pagina -> overzichtOpen = false; scope.launch { actieveLijst.scrollToItem(pagina) } },
            onBewerk = { n -> notitieBewerken = NotitieBewerking(n.paginaNr, n.id, n.tekst) },
            onBladwijzerWeg = { pagina -> viewModel.zetBladwijzer(pagina, false) },
            onSluit = { overzichtOpen = false },
            onDelen = {
                val titel = (status as? ViewerStatus.Klaar)?.titel.orEmpty()
                Delen.tekst(
                    context,
                    onderwerp = resources.getString(R.string.notities_van, titel),
                    tekst = Delen.notitiesAlsTekst(
                        resources.getString(R.string.notities_van, titel), bladwijzers, notitieLijst,
                        pagina = { resources.getString(R.string.pagina_nummer, it + 1) },
                        bladwijzer = resources.getString(R.string.bladwijzer),
                    ),
                )
            },
        )
    }
    if (markerenOpen) {
        MarkeerDialoog(
            woorden = markeerwoorden,
            onVoegToe = viewModel::voegMarkeerwoordToe,
            onVerwijder = viewModel::verwijderMarkeerwoord,
            onSluit = { markerenOpen = false },
        )
    }

    if (inhoudOpen && klaar != null) {
        InhoudPaneel(
            koppen = koppen,
            aantalPaginas = klaar.maten.size,
            huidig = huidigePagina,
            onGa = { pagina -> inhoudOpen = false; scope.launch { actieveLijst.scrollToItem(pagina) } },
            onSluit = { inhoudOpen = false },
        )
    }

    if (gaNaarOpen && klaar != null) {
        GaNaarDialoog(
            aantal = klaar.maten.size,
            onGa = { pagina -> gaNaarOpen = false; scope.launch { actieveLijst.scrollToItem(pagina - 1) } },
            onAnnuleer = { gaNaarOpen = false }
        )
    }
}

private fun paginaInHetMidden(lijst: LazyListState): Int {
    val info = lijst.layoutInfo
    val midden = (info.viewportStartOffset + info.viewportEndOffset) / 2
    return info.visibleItemsInfo.firstOrNull { midden in it.offset until it.offset + it.size }?.index
        ?: lijst.firstVisibleItemIndex
}

/**
 * Alle pagina's onder elkaar, met knijp-zoom.
 * - Twee vingers: zoomen en schuiven.  - Eén vinger: scrollen (en zijwaarts schuiven als ingezoomd).
 * - Dubbeltik: 2× inzoomen op die plek, of terug naar normaal.
 * - Tik: [onTik] krijgt de pagina en de plek in PDF-punten.
 */
@Composable
private fun Paginas(
    maten: List<Size>,
    lijst: LazyListState,
    laad: suspend (Int, Int) -> Bitmap?,
    markeringen: suspend (Int) -> List<Markering>,
    markeerSleutel: String,
    bladwijzers: Set<Int>,
    notitiePaginas: Set<Int>,
    voorleesVlakken: Pair<Int, List<RectF>>,
    onTik: ((pagina: Int, x: Float, y: Float) -> Unit)?,
) {
    val tik by rememberUpdatedState(onTik)
    val pdfMaten by rememberUpdatedState(maten)
    var zoom by remember { mutableFloatStateOf(1f) }
    var verschuiving by remember { mutableStateOf(Offset.Zero) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val breedte = constraints.maxWidth.toFloat()
        val hoogte = constraints.maxHeight.toFloat()

        // Schuiven begrenzen: de ingezoomde inhoud blijft het scherm vullen
        fun begrens(o: Offset, z: Float) = Offset(
            o.x.coerceIn(-(z - 1f) * breedte, 0f),
            o.y.coerceIn(-(z - 1f) * hoogte, 0f),
        )

        // Is de lijst boven of onder aan, dan schuift de rest van de veeg de uitsnede; anders blijft bij inzoomen een deel onbereikbaar
        val restSchuiven = remember(breedte, hoogte) {
            object : NestedScrollConnection {
                override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                    val oud = verschuiving
                    verschuiving = begrens(oud.copy(y = oud.y + available.y * zoom), zoom)
                    return Offset(0f, (verschuiving.y - oud.y) / zoom)
                }
            }
        }

        val padding = with(LocalDensity.current) { 8.dp.toPx() }
        // Scherper tekenen bij inzoomen (stappen 1× en 2×), anders wordt de tekst wazig
        val kwaliteit = if (zoom > 1.5f) 2f else 1f
        val paginaBreedtePx = PdfLezer.afgerondeBreedte((breedte - 2 * padding) * kwaliteit)

        LazyColumn(
            state = lijst,
            contentPadding = PaddingValues(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { plek ->
                        val opLijst = (plek - verschuiving) / zoom
                        val y = opLijst.y + lijst.layoutInfo.viewportStartOffset
                        val item = lijst.layoutInfo.visibleItemsInfo.firstOrNull { y >= it.offset && y < it.offset + it.size }
                        if (item != null) {
                            val schaal = pdfMaten[item.index].width / (breedte - 2 * padding)
                            tik?.invoke(item.index, (opLijst.x - padding) * schaal, (y - item.offset) * schaal)
                        }
                    }, onDoubleTap = { plek ->
                        if (zoom > 1f) {
                            zoom = 1f; verschuiving = Offset.Zero
                        } else {
                            zoom = 2f; verschuiving = begrens(-plek, 2f)
                        }
                    })
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            // Initial-fase: wij zien de vingers vóór de lijst, zodat knijpen niet ook scrollt
                            val gebeurtenis = awaitPointerEvent(PointerEventPass.Initial)
                            val vingers = gebeurtenis.changes.count { it.pressed }
                            if (vingers >= 2) {
                                val factor = gebeurtenis.calculateZoom()
                                val midden = gebeurtenis.calculateCentroid(useCurrent = true)
                                val nieuweZoom = (zoom * factor).coerceIn(1f, MAX_ZOOM)
                                val o = midden - (midden - verschuiving) * (nieuweZoom / zoom) + gebeurtenis.calculatePan()
                                zoom = nieuweZoom
                                verschuiving = begrens(o, nieuweZoom)
                                gebeurtenis.changes.forEach { it.consume() }
                            } else if (zoom > 1f && vingers == 1) {
                                val dx = gebeurtenis.changes.first().positionChange().x
                                verschuiving = begrens(verschuiving.copy(x = verschuiving.x + dx), zoom)
                            }
                        } while (gebeurtenis.changes.any { it.pressed })
                    }
                }
                .nestedScroll(restSchuiven)
                .graphicsLayer {
                    scaleX = zoom; scaleY = zoom
                    translationX = verschuiving.x; translationY = verschuiving.y
                    transformOrigin = TransformOrigin(0f, 0f)
                }
        ) {
            items(maten.size, key = { it }) { index ->
                Pagina(
                    index, maten[index], paginaBreedtePx, laad, markeringen, markeerSleutel, index in bladwijzers, index in notitiePaginas,
                    voorlezen = if (voorleesVlakken.first == index) voorleesVlakken.second else emptyList(),
                )
            }
        }
    }
}

@Composable
private fun Pagina(
    index: Int,
    maat: Size,
    breedtePx: Int,
    laad: suspend (Int, Int) -> Bitmap?,
    markeringen: suspend (Int) -> List<Markering>,
    markeerSleutel: String,
    bladwijzer: Boolean,
    notitie: Boolean,
    voorlezen: List<RectF>,
) {
    // Vorige afbeelding blijft staan tot de scherpere klaar is (geen wit flitsen bij zoomen)
    var bitmap by remember(index) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(index, breedtePx) { laad(index, breedtePx)?.let { bitmap = it } }
    // Gele markeringen van de zoekwoorden (in PDF-punten)
    val vlakken by produceState(emptyList<Markering>(), index, markeerSleutel) { value = markeringen(index) }

    val beschrijving = stringResource(R.string.pagina_nummer, index + 1)
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(maat.width.toFloat() / maat.height.toFloat())
            .background(Leesmodus.kleuren(LocalLeesKleur.current).papier)
    ) {
        val filter = Leesmodus.filter(LocalLeesKleur.current)
        bitmap?.let {
            Image(it.asImageBitmap(), contentDescription = beschrijving, contentScale = ContentScale.FillBounds, colorFilter = filter, modifier = Modifier.fillMaxSize())
        }
        if (vlakken.isNotEmpty()) {
            Canvas(Modifier.fillMaxSize()) {
                val schaal = size.width / maat.width
                vlakken.forEach { (r, kleur) ->
                    drawRect(Color(kleur), topLeft = Offset(r.left * schaal, r.top * schaal), size = androidx.compose.ui.geometry.Size(r.width() * schaal, r.height() * schaal))
                }
            }
        }
        // Woord dat nu voorgelezen wordt: oranje
        if (voorlezen.isNotEmpty()) {
            Canvas(Modifier.fillMaxSize()) {
                val schaal = size.width / maat.width
                voorlezen.forEach { r ->
                    drawRect(Color(VOORLEES_KLEUR), topLeft = Offset(r.left * schaal, r.top * schaal), size = androidx.compose.ui.geometry.Size(r.width() * schaal, r.height() * schaal))
                }
            }
        }
        // Lintje (bladwijzer) rechtsboven, notitie-teken linksboven
        if (bladwijzer) {
            Icon(
                painterResource(R.drawable.ic_bladwijzer), contentDescription = stringResource(R.string.bladwijzer),
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.align(Alignment.TopEnd).padding(end = 12.dp).size(28.dp)
            )
        }
        if (notitie) {
            Icon(
                painterResource(R.drawable.ic_notitie), contentDescription = stringResource(R.string.notitie),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.align(Alignment.TopStart).padding(8.dp).size(24.dp)
            )
        }
    }
}

/**
 * Inhoudsopgave als paneel van onderen. Koppen ingesprongen per niveau; het onderdeel waar je nu bent is gemarkeerd.
 * Artikelen (vaak honderden) staan standaard uit, tenzij er geen andere koppen zijn.
 * Geen koppen gevonden? Dan pagina's in blokken van 50.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InhoudPaneel(
    koppen: List<KopEntity>,
    aantalPaginas: Int,
    huidig: Int,
    onGa: (Int) -> Unit,
    onSluit: () -> Unit,
) {
    val heeftAndereKoppen = koppen.any { it.niveau < NIVEAU_ARTIKEL }
    var artikelen by rememberSaveable { mutableStateOf(!heeftAndereKoppen) }
    val zichtbaar = if (artikelen) koppen else koppen.filter { it.niveau < NIVEAU_ARTIKEL }
    val minNiveau = zichtbaar.minOfOrNull { it.niveau } ?: 1
    // Huidig onderdeel: laatste kop die op of vóór de huidige pagina begint
    val huidigeKop = zichtbaar.lastOrNull { it.paginaNr <= huidig }?.id
    val startIndex = zichtbaar.indexOfFirst { it.id == huidigeKop }.coerceAtLeast(0)
    val lijst = rememberLazyListState(initialFirstVisibleItemIndex = (startIndex - 2).coerceAtLeast(0))

    ModalBottomSheet(onDismissRequest = onSluit) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.inhoud), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            if (heeftAndereKoppen && koppen.any { it.niveau == NIVEAU_ARTIKEL }) {
                FilterChip(selected = artikelen, onClick = { artikelen = !artikelen }, label = { Text(stringResource(R.string.artikelen_tonen)) })
            }
        }
        if (koppen.isEmpty()) {
            Text(
                stringResource(R.string.geen_inhoud),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp)
            )
        }
        LazyColumn(state = lijst, modifier = Modifier.fillMaxWidth().heightIn(max = 560.dp)) {
            if (koppen.isEmpty()) {
                items((0 until aantalPaginas step 50).toList()) { van ->
                    val tot = (van + 49).coerceAtMost(aantalPaginas - 1)
                    InhoudRegel(stringResource(R.string.paginas_van_tot, van + 1, tot + 1), van + 1, 0, huidig in van..tot) { onGa(van) }
                }
            } else {
                items(zichtbaar, key = { it.id }) { k ->
                    InhoudRegel(k.titel, k.paginaNr + 1, k.niveau - minNiveau, k.id == huidigeKop) { onGa(k.paginaNr) }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

private const val NIVEAU_ARTIKEL = 7

@Composable
private fun InhoudRegel(titel: String, pagina: Int, inspringen: Int, huidig: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .background(if (huidig) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .padding(start = 16.dp + 16.dp * inspringen.coerceAtMost(4), end = 16.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            titel,
            style = if (inspringen == 0) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            maxLines = 4, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(pagina.toString(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Balk onderin tijdens het voorlezen: zin terug, afspelen/pauze, zin vooruit, pagina, snelheid, slaaptimer en stoppen. */
@Composable
private fun VoorleesBalk(
    status: VoorleesStatus,
    onAfspelen: () -> Unit,
    onPauze: () -> Unit,
    onSpring: (Int) -> Unit,
    onSnelheid: (Float) -> Unit,
    onTimer: (Int) -> Unit,
    onStop: () -> Unit,
) {
    val paginaNaam = stringResource(R.string.pagina_nummer, status.pagina + 1)
    androidx.compose.material3.BottomAppBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        IconButton(onClick = { onSpring(-1) }, enabled = status.bezig) {
            Icon(painterResource(R.drawable.ic_vorige_zin), contentDescription = stringResource(R.string.vorige_zin))
        }
        AfspeelKnop(status, onAfspelen, onPauze)
        IconButton(onClick = { onSpring(1) }, enabled = status.bezig) {
            Icon(painterResource(R.drawable.ic_volgende_zin), contentDescription = stringResource(R.string.volgende_zin))
        }
        Text(
            when (status.stand) {
                VoorleesStatus.Stand.STARTEN -> stringResource(R.string.voorlezen_starten)
                VoorleesStatus.Stand.KLAAR -> stringResource(R.string.voorlezen_klaar)
                // Bij extra grote letters is er naast de knoppen geen plaats voor het hele woord
                else -> if (LocalDensity.current.fontScale > 1.3f) "${status.pagina + 1}" else paginaNaam
            },
            style = MaterialTheme.typography.labelLarge, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 4.dp).then(if (status.bezig) Modifier.semantics { contentDescription = paginaNaam } else Modifier)
        )
        // Snelheid: elke tik de volgende stap (0,75× → 1× → … → 2× → 0,75×)
        TextButton(onClick = {
            val i = Voorlezer.SNELHEDEN.indexOf(status.snelheid)
            onSnelheid(Voorlezer.SNELHEDEN[(i + 1) % Voorlezer.SNELHEDEN.size])
        }) {
            Text(stringResource(R.string.snelheid_x, status.snelheid.toString().removeSuffix(".0").replace('.', ',')))
        }
        Box {
            var open by remember { mutableStateOf(false) }
            IconButton(onClick = { open = true }, enabled = status.bezig) {
                Icon(
                    painterResource(R.drawable.ic_slaaptimer),
                    contentDescription = if (status.timer > 0) stringResource(R.string.slaaptimer_aan, status.timer) else stringResource(R.string.slaaptimer),
                    tint = if (status.timer > 0) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                )
            }
            DropdownMenu(open, onDismissRequest = { open = false }) {
                (listOf(0) + Voorlezer.TIMERS).forEach { minuten ->
                    DropdownMenuItem(
                        text = { Text(if (minuten == 0) stringResource(R.string.slaaptimer_uit) else stringResource(R.string.slaaptimer_na, minuten)) },
                        leadingIcon = { RadioButton(status.timer == minuten, onClick = null) },
                        onClick = { open = false; onTimer(minuten) },
                    )
                }
            }
        }
        IconButton(onClick = onStop) {
            Icon(painterResource(R.drawable.ic_sluiten), contentDescription = stringResource(R.string.voorlezen_stoppen))
        }
    }
}

@Composable
private fun AfspeelKnop(status: VoorleesStatus, onAfspelen: () -> Unit, onPauze: () -> Unit) {
    when (status.stand) {
        VoorleesStatus.Stand.LEZEN -> IconButton(onClick = onPauze) {
            Icon(painterResource(R.drawable.ic_pauze), contentDescription = stringResource(R.string.pauzeren))
        }
        VoorleesStatus.Stand.STARTEN -> CircularProgressIndicator(Modifier.padding(12.dp).size(24.dp))
        else -> IconButton(onClick = onAfspelen) {
            Icon(painterResource(R.drawable.ic_afspelen), contentDescription = stringResource(R.string.afspelen))
        }
    }
}

/** Op de hoofdschermen, boven de pil: wat er voorgelezen wordt. Tik = naar het document. */
@Composable
fun VoorleesMini(status: VoorleesStatus, onOpen: (() -> Unit)?, onAfspelen: () -> Unit, onPauze: () -> Unit, onStop: () -> Unit, modifier: Modifier = Modifier) {
    val tikbaar = if (onOpen != null) Modifier.clickable(onClick = onOpen) else Modifier
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.secondaryContainer, shadowElevation = 6.dp, modifier = modifier.fillMaxWidth().height(VoorleesMiniHoogte)) {
        Row(tikbaar.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(status.titel, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (status.los != null) stringResource(status.los.soort) else if (status.pagina >= 0) stringResource(R.string.voorlezen_pagina, status.pagina + 1) else stringResource(R.string.voorlezen_starten),
                    style = MaterialTheme.typography.bodySmall, maxLines = 1,
                )
            }
            AfspeelKnop(status, onAfspelen, onPauze)
            IconButton(onClick = onStop) { Icon(painterResource(R.drawable.ic_sluiten), contentDescription = stringResource(R.string.voorlezen_stoppen)) }
        }
    }
}

val VoorleesMiniHoogte = 56.dp

/** Uitleg als er geen (Nederlands) voorleesprogramma op de telefoon staat, met knoppen naar Android. */
@Composable
internal fun GeenVoorleesprogrammaDialoog(geenStem: Boolean, onSluit: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    AlertDialog(
        onDismissRequest = onSluit,
        title = { Text(stringResource(if (geenStem) R.string.tts_geen_nl_titel else R.string.tts_geen_titel)) },
        text = { Text(stringResource(if (geenStem) R.string.tts_geen_nl_uitleg else R.string.tts_geen_uitleg)) },
        confirmButton = {
            TextButton(onClick = {
                val intent = if (geenStem) android.content.Intent(android.speech.tts.TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)
                else android.content.Intent("com.android.settings.TTS_SETTINGS")
                runCatching { context.startActivity(intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
                onSluit()
            }) { Text(stringResource(if (geenStem) R.string.tts_stem_installeren else R.string.tts_naar_instellingen)) }
        },
        dismissButton = { TextButton(onClick = onSluit) { Text(stringResource(R.string.sluiten)) } }
    )
}

/** Zoekbalk bovenin de viewer: zoekveld, "3 van 12" en pijltjes naar de vorige/volgende pagina met een treffer. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ZoekBalk(
    term: String,
    onTerm: (String) -> Unit,
    treffers: List<Int>,
    huidig: Int,
    onGa: (Int) -> Unit,
    onSluit: () -> Unit,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (term.isBlank()) focus.requestFocus() }
    // Positie in de lijst met treffers: de eerste treffer op of na de huidige pagina
    val positie = treffers.indexOfFirst { it >= huidig }.let { if (it < 0) treffers.size - 1 else it }
    TopAppBar(
        navigationIcon = {
            IconButton(onClick = onSluit) {
                Icon(painterResource(R.drawable.ic_sluiten), contentDescription = stringResource(R.string.zoeken_stoppen))
            }
        },
        title = {
            TextField(
                value = term,
                onValueChange = onTerm,
                singleLine = true,
                placeholder = { Text(stringResource(R.string.zoeken_in_document)) },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                ),
                modifier = Modifier.fillMaxWidth().focusRequester(focus)
            )
        },
        actions = {
            if (term.isNotBlank()) {
                Text(
                    if (treffers.isEmpty()) "0" else "${positie + 1}/${treffers.size}",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
            IconButton(
                onClick = { treffers.lastOrNull { it < huidig }?.let(onGa) },
                enabled = treffers.any { it < huidig }
            ) { Icon(painterResource(R.drawable.ic_omhoog), contentDescription = stringResource(R.string.vorige_treffer)) }
            IconButton(
                onClick = { treffers.firstOrNull { it > huidig }?.let(onGa) },
                enabled = treffers.any { it > huidig }
            ) { Icon(painterResource(R.drawable.ic_omlaag), contentDescription = stringResource(R.string.volgende_treffer)) }
        }
    )
}

@Composable
private fun GaNaarDialoog(aantal: Int, onGa: (Int) -> Unit, onAnnuleer: () -> Unit) {
    var tekst by rememberSaveable { mutableStateOf("") }
    val nummer = tekst.toIntOrNull()?.takeIf { it in 1..aantal }
    AlertDialog(
        onDismissRequest = onAnnuleer,
        title = { Text(stringResource(R.string.ga_naar_pagina)) },
        text = {
            OutlinedTextField(
                value = tekst,
                onValueChange = { nieuw -> tekst = nieuw.filter(Char::isDigit).take(5) },
                singleLine = true,
                label = { Text(stringResource(R.string.paginanummer, aantal)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        },
        confirmButton = { TextButton(onClick = { nummer?.let(onGa) }, enabled = nummer != null) { Text(stringResource(R.string.ga)) } },
        dismissButton = { TextButton(onClick = onAnnuleer) { Text(stringResource(R.string.annuleren)) } }
    )
}
