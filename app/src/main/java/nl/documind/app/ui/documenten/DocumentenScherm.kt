package nl.documind.app.ui.documenten

import android.content.res.Resources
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import nl.documind.app.R
import nl.documind.app.data.ImportResultaat
import nl.documind.app.data.Sortering

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentenScherm(
    onTerug: () -> Unit,
    onOpen: (documentId: Long) -> Unit,
    viewModel: DocumentenViewModel = viewModel(factory = DocumentenViewModel.Factory),
) {
    val documenten by viewModel.documenten.collectAsStateWithLifecycle()
    val import by viewModel.import.collectAsStateWithLifecycle()
    val sortering by viewModel.sortering.collectAsStateWithLifecycle()
    val mappen by viewModel.mappen.collectAsStateWithLifecycle()
    val tags by viewModel.tags.collectAsStateWithLifecycle()
    val melding by viewModel.melding.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    var sorteerMenu by remember { mutableStateOf(false) }

    // Android-bestandskiezer, alleen PDF's, meerdere tegelijk
    val kiezer = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        viewModel.importeer(uris)
    }

    // Uitkomst van een import één keer tonen
    LaunchedEffect(import.resultaten) {
        val resultaten = import.resultaten ?: return@LaunchedEffect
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
            TopAppBar(
                title = { Text(stringResource(R.string.documenten)) },
                navigationIcon = {
                    IconButton(onClick = onTerug) {
                        Icon(painterResource(R.drawable.ic_terug), contentDescription = stringResource(R.string.terug))
                    }
                },
                actions = {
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
            if (!import.bezig) {
                ExtendedFloatingActionButton(
                    onClick = { kiezer.launch(arrayOf("application/pdf")) },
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
                else -> LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(lijst, key = { it.document.id }) { w ->
                        DocumentKaart(w, mappen, tags, viewModel, onOpen = { onOpen(w.document.id) })
                    }
                }
            }
        }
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
