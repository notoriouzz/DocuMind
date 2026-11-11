package nl.documind.app.ui.bibliotheek

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import nl.documind.app.R
import nl.documind.app.data.db.MapEntity
import nl.documind.app.data.db.TagEntity
import nl.documind.app.ui.documenten.BevestigDialoog
import nl.documind.app.ui.documenten.DocumentKaart
import nl.documind.app.ui.documenten.LegeTekst
import nl.documind.app.ui.documenten.NaamDialoog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BibliotheekScherm(
    onTerug: () -> Unit,
    onOpen: (documentId: Long) -> Unit,
    onZoeken: () -> Unit,
    viewModel: BibliotheekViewModel = viewModel(factory = BibliotheekViewModel.Factory),
) {
    val resultaten by viewModel.resultaten.collectAsStateWithLifecycle()
    val zoekterm by viewModel.zoekterm.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val mappen by viewModel.mappen.collectAsStateWithLifecycle()
    val tags by viewModel.tags.collectAsStateWithLifecycle()
    val melding by viewModel.melding.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    var beheren by rememberSaveable { mutableStateOf(false) }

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
            TopAppBar(
                title = { Text(stringResource(R.string.bibliotheek)) },
                navigationIcon = {
                    IconButton(onClick = onTerug) {
                        Icon(painterResource(R.drawable.ic_terug), contentDescription = stringResource(R.string.terug))
                    }
                },
                actions = {
                    IconButton(onClick = onZoeken) {
                        Icon(painterResource(R.drawable.ic_zoeken), contentDescription = stringResource(R.string.zoeken_in_documenten))
                    }
                    IconButton(onClick = { beheren = true }) {
                        Icon(painterResource(R.drawable.ic_bewerken), contentDescription = stringResource(R.string.mappen_en_tags_beheren))
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { innerPadding ->
        Column(Modifier.padding(innerPadding).fillMaxSize()) {
            // Zoekveld
            OutlinedTextField(
                value = zoekterm,
                onValueChange = viewModel::zoek,
                singleLine = true,
                placeholder = { Text(stringResource(R.string.zoeken_op_titel)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_zoeken), contentDescription = null) },
                trailingIcon = {
                    if (zoekterm.isNotEmpty()) {
                        IconButton(onClick = { viewModel.zoek("") }) {
                            Icon(painterResource(R.drawable.ic_sluiten), contentDescription = stringResource(R.string.zoekterm_wissen))
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
            )

            // Filters: Alles, Favorieten, mappen, tags
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item { FilterKnop(stringResource(R.string.alles), filter == Filter.Alles) { viewModel.kiesFilter(Filter.Alles) } }
                item {
                    FilterKnop(stringResource(R.string.favorieten), filter == Filter.Favorieten, icoon = R.drawable.ic_ster) {
                        viewModel.kiesFilter(Filter.Favorieten)
                    }
                }
                items(mappen, key = { "m${it.id}" }) { m ->
                    FilterKnop(m.naam, filter == Filter.InMap(m.id), icoon = R.drawable.ic_map) { viewModel.kiesFilter(Filter.InMap(m.id)) }
                }
                items(tags, key = { "t${it.id}" }) { t ->
                    FilterKnop("#${t.naam}", filter == Filter.MetTag(t.id)) { viewModel.kiesFilter(Filter.MetTag(t.id)) }
                }
            }

            val lijst = resultaten
            when {
                lijst == null -> Unit
                lijst.isEmpty() -> LegeTekst(stringResource(R.string.niets_gevonden))
                else -> LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(lijst, key = { it.document.id }) { w ->
                        DocumentKaart(w, mappen, tags, viewModel, onOpen = { onOpen(w.document.id) })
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
}

@Composable
private fun FilterKnop(tekst: String, gekozen: Boolean, icoon: Int? = null, onClick: () -> Unit) {
    FilterChip(
        selected = gekozen,
        onClick = onClick,
        label = { Text(tekst) },
        leadingIcon = icoon?.let { { Icon(painterResource(it), contentDescription = null, modifier = Modifier.size(18.dp)) } }
    )
}

private sealed interface BeheerActie {
    data object NieuweMap : BeheerActie
    data class HernoemMap(val map: MapEntity) : BeheerActie
    data class VerwijderMap(val map: MapEntity) : BeheerActie
    data class VerwijderTag(val tag: TagEntity) : BeheerActie
}

/** Mappen maken/hernoemen/verwijderen en tags verwijderen. Documenten blijven altijd bestaan. */
@Composable
private fun BeheerDialoog(
    mappen: List<MapEntity>, tags: List<TagEntity>, fout: String?,
    onNieuweMap: (String) -> Unit, onHernoemMap: (Long, String) -> Unit,
    onVerwijderMap: (Long) -> Unit, onVerwijderTag: (Long) -> Unit,
    onKlaar: () -> Unit,
) {
    var actie by remember { mutableStateOf<BeheerActie?>(null) }
    AlertDialog(
        onDismissRequest = onKlaar,
        title = { Text(stringResource(R.string.mappen_en_tags_beheren)) },
        text = {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                if (fout != null) {
                    Text(fout, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 8.dp))
                }
                Text(stringResource(R.string.mappen), style = MaterialTheme.typography.titleSmall)
                if (mappen.isEmpty()) Text(stringResource(R.string.nog_geen_mappen), color = MaterialTheme.colorScheme.onSurfaceVariant)
                mappen.forEach { m ->
                    BeheerRegel(m.naam, onHernoem = { actie = BeheerActie.HernoemMap(m) }, onVerwijder = { actie = BeheerActie.VerwijderMap(m) })
                }
                TextButton(onClick = { actie = BeheerActie.NieuweMap }) { Text(stringResource(R.string.nieuwe_map)) }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Text(stringResource(R.string.tags), style = MaterialTheme.typography.titleSmall)
                if (tags.isEmpty()) Text(stringResource(R.string.nog_geen_tags), color = MaterialTheme.colorScheme.onSurfaceVariant)
                tags.forEach { t -> BeheerRegel("#${t.naam}", onHernoem = null, onVerwijder = { actie = BeheerActie.VerwijderTag(t) }) }
            }
        },
        confirmButton = { TextButton(onClick = onKlaar) { Text(stringResource(R.string.klaar)) } }
    )

    val sluit = { actie = null }
    when (val a = actie) {
        BeheerActie.NieuweMap -> NaamDialoog(
            stringResource(R.string.nieuwe_map), stringResource(R.string.naam), "",
            onBevestig = { onNieuweMap(it); sluit() }, onAnnuleer = sluit
        )
        is BeheerActie.HernoemMap -> NaamDialoog(
            stringResource(R.string.map_hernoemen), stringResource(R.string.naam), a.map.naam,
            onBevestig = { onHernoemMap(a.map.id, it); sluit() }, onAnnuleer = sluit
        )
        is BeheerActie.VerwijderMap -> BevestigDialoog(
            stringResource(R.string.map_verwijderen_titel), stringResource(R.string.map_verwijderen_uitleg, a.map.naam),
            stringResource(R.string.verwijderen), onBevestig = { onVerwijderMap(a.map.id); sluit() }, onAnnuleer = sluit
        )
        is BeheerActie.VerwijderTag -> BevestigDialoog(
            stringResource(R.string.tag_verwijderen_titel), stringResource(R.string.tag_verwijderen_uitleg, a.tag.naam),
            stringResource(R.string.verwijderen), onBevestig = { onVerwijderTag(a.tag.id); sluit() }, onAnnuleer = sluit
        )
        null -> Unit
    }
}

@Composable
private fun BeheerRegel(tekst: String, onHernoem: (() -> Unit)?, onVerwijder: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(tekst, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        if (onHernoem != null) {
            IconButton(onClick = onHernoem) {
                Icon(painterResource(R.drawable.ic_bewerken), contentDescription = stringResource(R.string.hernoemen_van, tekst))
            }
        } else {
            Spacer(Modifier.width(48.dp))
        }
        IconButton(onClick = onVerwijder) {
            Icon(painterResource(R.drawable.ic_prullenbak), contentDescription = stringResource(R.string.verwijderen_van, tekst), tint = MaterialTheme.colorScheme.error)
        }
    }
}
