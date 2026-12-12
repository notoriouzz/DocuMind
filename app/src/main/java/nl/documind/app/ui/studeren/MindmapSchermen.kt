package nl.documind.app.ui.studeren

import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.toRoute
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import nl.documind.app.DocuMindApp
import nl.documind.app.R
import nl.documind.app.data.DocumentRepository
import nl.documind.app.data.db.DocumentEntity
import nl.documind.app.navigation.Mindmap as MindmapRoute
import nl.documind.app.rag.Kop
import nl.documind.app.study.Knoop
import nl.documind.app.ui.NEDERLANDS
import nl.documind.app.study.Mindmap
import nl.documind.app.study.Plek

/** De documenten waar een mindmap van te maken is. */
class MindmapsViewModel(repository: DocumentRepository) : ViewModel() {
    /** null = nog niet geladen. */
    val documenten = inScherm<List<DocumentEntity>?>(repository.volgMetKoppen(), null)

    companion object {
        val Factory = viewModelFactory { initializer { MindmapsViewModel((this[APPLICATION_KEY] as DocuMindApp).container.documentRepository) } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MindmapsScherm(onTerug: () -> Unit, onOpen: (documentId: Long) -> Unit, viewModel: MindmapsViewModel = viewModel(factory = MindmapsViewModel.Factory)) {
    val documenten by viewModel.documenten.collectAsStateWithLifecycle()
    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.mindmaps)) }, navigationIcon = { Terugknop(onTerug) }) }) { binnen ->
        val lijst = documenten ?: return@Scaffold
        LazyColumn(Modifier.padding(binnen).fillMaxSize()) {
            items(lijst, key = { it.id }) { d ->
                Text(
                    d.titel, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().clickable(role = Role.Button) { onOpen(d.id) }.padding(horizontal = 16.dp, vertical = 16.dp),
                )
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            }
            item { Grijs(stringResource(if (lijst.isEmpty()) R.string.mindmap_leeg else R.string.mindmap_uitleg), Modifier.padding(16.dp)) }
        }
    }
}

/** Onthoudt ook wat er uitgeklapt is en waar je was, zodat je na het bekijken van een pagina verder kunt. */
class MindmapViewModel(savedStateHandle: SavedStateHandle, repository: DocumentRepository) : ViewModel() {
    val documentId = savedStateHandle.toRoute<MindmapRoute>().documentId
    var wortel by mutableStateOf<Knoop?>(null)
        private set
    var open by mutableStateOf(setOf(0))
    var gekozen by mutableIntStateOf(0)
    var schaal by mutableFloatStateOf(1f)
    /** null = nog niet geplaatst. */
    var schuif by mutableStateOf<Offset?>(null)

    init {
        viewModelScope.launch {
            val document = repository.haalDocument(documentId) ?: return@launch
            wortel = Mindmap.bouw(document.titel, repository.volgKoppen(documentId).first().map { Kop(it.niveau, it.titel, it.paginaNr) })
        }
    }

    companion object {
        val Factory = viewModelFactory { initializer { MindmapViewModel(createSavedStateHandle(), (this[APPLICATION_KEY] as DocuMindApp).container.documentRepository) } }
    }
}

// Twee kolommen passen samen op een telefoon van 360 dp breed
private val BREEDTE = 156.dp
private val TUSSEN = 24.dp
private val RIJ_TUSSEN = 10.dp
private val RAND = 12.dp
private const val REGELS = 4

/** De mindmap: schuiven, zoomen, en op een onderdeel tikken om het uit te klappen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MindmapScherm(onTerug: () -> Unit, onPagina: (documentId: Long, pagina: Int) -> Unit, viewModel: MindmapViewModel = viewModel(factory = MindmapViewModel.Factory)) {
    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.mindmap)) }, navigationIcon = { Terugknop(onTerug) }) }) { binnen ->
        val wortel = viewModel.wortel ?: return@Scaffold
        val plekken = remember(wortel, viewModel.open) { Mindmap.plaats(wortel, viewModel.open) }
        Column(Modifier.padding(top = binnen.calculateTopPadding()).fillMaxSize()) {
            Kaart(viewModel, plekken, Modifier.weight(1f))
            val k = plekken.firstOrNull { it.knoop.nr == viewModel.gekozen }?.knoop ?: wortel
            Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.navigationBarsPadding().heightIn(min = 72.dp).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (k.nr == 0) Grijs(stringResource(R.string.mindmap_bediening), Modifier.weight(1f))
                    else {
                        Text(k.titel, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 4, overflow = TextOverflow.Ellipsis)
                        Button(onClick = { onPagina(viewModel.documentId, k.paginaNr) }) { Text(stringResource(R.string.mindmap_pagina, k.paginaNr + 1)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Kaart(viewModel: MindmapViewModel, plekken: List<Plek>, modifier: Modifier) {
    val dichtheid = LocalDensity.current
    val scope = rememberCoroutineScope()
    var beweging by remember { mutableStateOf<Job?>(null) }
    // Ruimte voor vier regels, ook bij een grote letter. Android vergroot kleine letters meer dan grote, dus meten aan de letter zelf.
    val stijl = MaterialTheme.typography.bodySmall
    val vergroting = with(dichtheid) { stijl.fontSize.toDp().value } / stijl.fontSize.value
    val hoogte = (stijl.lineHeight.value * REGELS * vergroting + 12).dp
    val breedte = BREEDTE * vergroting.coerceIn(1f, 1.5f)
    fun x(p: Plek): Dp = RAND + (breedte + TUSSEN) * p.knoop.diepte
    fun y(p: Plek): Dp = RAND + (hoogte + RIJ_TUSSEN) * p.rij

    BoxWithConstraints(
        modifier.fillMaxWidth().clipToBounds().pointerInput(Unit) {
            detectTransformGestures { midden, verschuif, zoom, _ ->
                beweging?.cancel()
                val nieuw = (viewModel.schaal * zoom).coerceIn(0.3f, 2f)
                val schuif = viewModel.schuif ?: Offset.Zero
                viewModel.schuif = midden - (midden - schuif) * (nieuw / viewModel.schaal) + verschuif // het punt onder je vingers blijft staan
                viewModel.schaal = nieuw
            }
        }
    ) {
        val breedtePx = constraints.maxWidth
        val hoogtePx = constraints.maxHeight
        LaunchedEffect(Unit) { // begin: het document links, midden in beeld
            if (viewModel.schuif == null) viewModel.schuif = with(dichtheid) { Offset(0f, hoogtePx / 2f - (y(plekken.first()) + hoogte / 2).toPx()) }
        }
        val opPlek = plekken.associateBy { it.knoop.nr }

        fun tik(p: Plek) {
            viewModel.gekozen = p.knoop.nr
            if (p.knoop.kinderen.isEmpty()) return
            val gaatOpen = p.knoop.nr !in viewModel.open
            val straks = if (gaatOpen) viewModel.open + p.knoop.nr else viewModel.open - p.knoop.nr
            val nieuw = Mindmap.plaats(viewModel.wortel ?: return, straks).first { it.knoop.nr == p.knoop.nr }
            with(dichtheid) {
                val oud = viewModel.schuif ?: Offset.Zero
                // Het aangetikte onderdeel blijft eerst staan waar het stond …
                val vast = oud.copy(y = oud.y - (y(nieuw) - y(p)).toPx() * viewModel.schaal)
                beweging?.cancel()
                viewModel.schuif = vast
                if (gaatOpen) { // … en schuift dan naar het midden, zodat de nieuwe onderdelen rechts in beeld zijn
                    val rechts = (x(p) + breedte * 2 + TUSSEN + RAND).toPx() * viewModel.schaal
                    val doel = Offset(minOf(vast.x, breedtePx - rechts), hoogtePx / 2f - (y(nieuw) + hoogte / 2).toPx() * viewModel.schaal)
                    beweging = scope.launch { animate(Offset.VectorConverter, vast, doel) { nu, _ -> viewModel.schuif = nu } }
                }
            }
            viewModel.open = straks
        }

        val lijn = MaterialTheme.colorScheme.outline
        Box(
            Modifier.wrapContentSize(Alignment.TopStart, unbounded = true)
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = viewModel.schaal; scaleY = viewModel.schaal
                    translationX = viewModel.schuif?.x ?: 0f; translationY = viewModel.schuif?.y ?: 0f
                    alpha = if (viewModel.schuif == null) 0f else 1f
                }
                .size(x(plekken.maxBy { it.knoop.diepte }) + breedte + RAND, y(plekken.maxBy { it.rij }) + hoogte + RAND)
                .drawBehind {
                    for (p in plekken) {
                        val ouder = opPlek[p.ouder ?: continue] ?: continue
                        val van = Offset((x(ouder) + breedte).toPx(), (y(ouder) + hoogte / 2).toPx())
                        val tot = Offset(x(p).toPx(), (y(p) + hoogte / 2).toPx())
                        val midden = (van.x + tot.x) / 2
                        drawPath(Path().apply { moveTo(van.x, van.y); cubicTo(midden, van.y, midden, tot.y, tot.x, tot.y) }, lijn, style = Stroke(1.5.dp.toPx()))
                    }
                }
        ) {
            for (p in plekken) key(p.knoop.nr) {
                Onderdeel(p.knoop, p.knoop.nr in viewModel.open, p.knoop.nr == viewModel.gekozen, Modifier.offset(x(p), y(p)).size(breedte, hoogte)) { tik(p) }
            }
        }
    }
}

@Composable
private fun Onderdeel(k: Knoop, open: Boolean, gekozen: Boolean, modifier: Modifier, onTik: () -> Unit) {
    val kleuren = MaterialTheme.colorScheme
    val stand = if (k.kinderen.isEmpty()) null else stringResource(if (open) R.string.uitgeklapt else R.string.ingeklapt)
    Surface(
        onClick = onTik,
        modifier = modifier.semantics { if (stand != null) stateDescription = stand },
        shape = MaterialTheme.shapes.medium,
        color = when (k.diepte) { 0 -> kleuren.primaryContainer; 1 -> kleuren.secondaryContainer; else -> kleuren.surfaceContainerHigh },
        border = if (gekozen) BorderStroke(2.dp, kleuren.primary) else null,
    ) {
        Row(Modifier.padding(start = 10.dp, end = if (stand == null) 10.dp else 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(k.titel, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall.copy(hyphens = Hyphens.Auto, lineBreak = LineBreak.Paragraph, localeList = NEDERLANDS), maxLines = REGELS, overflow = TextOverflow.Ellipsis)
            if (stand != null) Icon(painterResource(R.drawable.ic_verder), contentDescription = null, modifier = Modifier.size(20.dp).rotate(if (open) 180f else 0f))
        }
    }
}
