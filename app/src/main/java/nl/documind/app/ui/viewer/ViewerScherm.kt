package nl.documind.app.ui.viewer

import android.graphics.Bitmap
import android.util.Size
import androidx.compose.foundation.Image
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
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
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
import kotlinx.coroutines.launch
import nl.documind.app.R
import nl.documind.app.pdf.PdfLezer

private const val MAX_ZOOM = 4f

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViewerScherm(
    onTerug: () -> Unit,
    viewModel: ViewerViewModel = viewModel(factory = ViewerViewModel.Factory),
) {
    val status by viewModel.status.collectAsStateWithLifecycle()
    val klaar = status as? ViewerStatus.Klaar

    // Lijst-positie: begint bij de laatst gelezen pagina (alleen de eerste keer)
    val lijst = rememberLazyListState()
    var startGezet by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(klaar) {
        if (klaar != null && !startGezet) {
            lijst.scrollToItem(klaar.startPagina)
            startGezet = true
        }
    }
    // Huidige pagina = de pagina in het midden van het scherm (dan klopt het ook bij de laatste pagina)
    val huidigePagina by remember { derivedStateOf { paginaInHetMidden(lijst) } }

    // Leespositie bewaren zodra de gebruiker even stil blijft op een pagina
    LaunchedEffect(klaar != null) {
        if (klaar == null) return@LaunchedEffect
        @OptIn(FlowPreview::class)
        snapshotFlow { paginaInHetMidden(lijst) }.distinctUntilChanged().debounce(600).collect { viewModel.bewaarPositie(it) }
    }

    var gaNaarOpen by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    if (klaar != null) {
                        TextButton(onClick = { gaNaarOpen = true }) {
                            Text(
                                stringResource(R.string.pagina_van, huidigePagina + 1, klaar.maten.size),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onTerug) {
                        Icon(painterResource(R.drawable.ic_terug), contentDescription = stringResource(R.string.terug))
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            Modifier.padding(innerPadding).fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHigh),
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
                is ViewerStatus.Klaar -> Paginas(s.maten, lijst, laad = viewModel::pagina)
            }
        }
    }

    if (gaNaarOpen && klaar != null) {
        GaNaarDialoog(
            aantal = klaar.maten.size,
            onGa = { pagina -> gaNaarOpen = false; scope.launch { lijst.scrollToItem(pagina - 1) } },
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
 */
@Composable
private fun Paginas(maten: List<Size>, lijst: LazyListState, laad: suspend (Int, Int) -> Bitmap?) {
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
                    detectTapGestures(onDoubleTap = { plek ->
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
                .graphicsLayer {
                    scaleX = zoom; scaleY = zoom
                    translationX = verschuiving.x; translationY = verschuiving.y
                    transformOrigin = TransformOrigin(0f, 0f)
                }
        ) {
            items(maten.size, key = { it }) { index ->
                Pagina(index, maten[index], paginaBreedtePx, laad)
            }
        }
    }
}

@Composable
private fun Pagina(index: Int, maat: Size, breedtePx: Int, laad: suspend (Int, Int) -> Bitmap?) {
    // Vorige afbeelding blijft staan tot de scherpere klaar is (geen wit flitsen bij zoomen)
    var bitmap by remember(index) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(index, breedtePx) { laad(index, breedtePx)?.let { bitmap = it } }

    val beschrijving = stringResource(R.string.pagina_nummer, index + 1)
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(maat.width.toFloat() / maat.height.toFloat())
            .background(Color.White)
    ) {
        bitmap?.let {
            Image(it.asImageBitmap(), contentDescription = beschrijving, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
        }
    }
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
