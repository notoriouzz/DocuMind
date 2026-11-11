package nl.documind.app.ui.documenten

import android.content.Context
import android.graphics.Bitmap
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import nl.documind.app.R
import nl.documind.app.data.ImportResultaat
import nl.documind.app.data.Sortering
import nl.documind.app.data.db.DocumentEntity
import java.text.DateFormat
import java.util.Date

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
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current

    // Welke dialoog open is (id van het document), bewaard bij draaien van het scherm
    var hernoemId by rememberSaveable { mutableStateOf<Long?>(null) }
    var verwijderId by rememberSaveable { mutableStateOf<Long?>(null) }
    var sorteerMenu by remember { mutableStateOf(false) }

    // Android-bestandskiezer, alleen PDF's, meerdere tegelijk
    val kiezer = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        viewModel.importeer(uris)
    }

    // Uitkomst van een import één keer tonen
    LaunchedEffect(import.resultaten) {
        val resultaten = import.resultaten ?: return@LaunchedEffect
        snackbar.showSnackbar(importMelding(context, resultaten), withDismissAction = true, duration = SnackbarDuration.Long)
        viewModel.resultatenGetoond()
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
                lijst.isEmpty() && !import.bezig -> LegeLijst()
                else -> LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(lijst, key = { it.id }) { document ->
                        DocumentRegel(
                            document = document,
                            miniatuur = { viewModel.miniatuur(document) },
                            onOpen = { onOpen(document.id) },
                            onHernoem = { hernoemId = document.id },
                            onVerwijder = { verwijderId = document.id },
                        )
                    }
                }
            }
        }
    }

    // ---------- Dialogen ----------
    documenten?.firstOrNull { it.id == hernoemId }?.let { doc ->
        HernoemDialoog(doc.titel, onBevestig = { viewModel.hernoem(doc.id, it); hernoemId = null }, onAnnuleer = { hernoemId = null })
    }
    documenten?.firstOrNull { it.id == verwijderId }?.let { doc ->
        AlertDialog(
            onDismissRequest = { verwijderId = null },
            title = { Text(stringResource(R.string.verwijderen_titel)) },
            text = { Text(stringResource(R.string.verwijderen_uitleg, doc.titel)) },
            confirmButton = {
                TextButton(onClick = { viewModel.verwijder(doc); verwijderId = null }) {
                    Text(stringResource(R.string.verwijderen), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { verwijderId = null }) { Text(stringResource(R.string.annuleren)) } }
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

@Composable
private fun LegeLijst() {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(
            stringResource(R.string.documenten_leeg),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun DocumentRegel(
    document: DocumentEntity,
    miniatuur: suspend () -> Bitmap?,
    onOpen: () -> Unit,
    onHernoem: () -> Unit,
    onVerwijder: () -> Unit,
) {
    val context = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    ElevatedCard(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Miniatuur(document.hash, miniatuur)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(document.titel, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    pluralStringResource(R.plurals.aantal_paginas, document.aantalPaginas, document.aantalPaginas) +
                        " · " + Formatter.formatShortFileSize(context, document.grootteBytes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    stringResource(R.string.toegevoegd_op, DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(document.toegevoegdOp))),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(painterResource(R.drawable.ic_meer), contentDescription = stringResource(R.string.meer_opties, document.titel))
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.hernoemen)) }, onClick = { menu = false; onHernoem() })
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.verwijderen), color = MaterialTheme.colorScheme.error) },
                        onClick = { menu = false; onVerwijder() }
                    )
                }
            }
        }
    }
}

/** Miniatuur van pagina 1; grijs vlak zolang hij nog getekend wordt. */
@Composable
private fun Miniatuur(sleutel: String, laad: suspend () -> Bitmap?) {
    val bitmap by produceState<Bitmap?>(initialValue = null, sleutel) { value = laad() }
    val vorm = RoundedCornerShape(4.dp)
    val modifier = Modifier
        .size(width = 48.dp, height = 68.dp)
        .clip(vorm)
        .background(MaterialTheme.colorScheme.surfaceVariant)
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, vorm)
    val b = bitmap
    if (b != null) {
        Image(b.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, alignment = Alignment.TopCenter, modifier = modifier)
    } else {
        Box(modifier)
    }
}

@Composable
private fun HernoemDialoog(huidig: String, onBevestig: (String) -> Unit, onAnnuleer: () -> Unit) {
    // Huidige naam staat geselecteerd: meteen typen vervangt hem
    var tekst by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(huidig, selection = TextRange(0, huidig.length)))
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() } // toetsenbord direct open
    AlertDialog(
        onDismissRequest = onAnnuleer,
        title = { Text(stringResource(R.string.hernoemen)) },
        text = {
            OutlinedTextField(
                value = tekst, onValueChange = { tekst = it }, singleLine = true,
                label = { Text(stringResource(R.string.titel)) },
                modifier = Modifier.focusRequester(focus)
            )
        },
        confirmButton = { TextButton(onClick = { onBevestig(tekst.text) }, enabled = tekst.text.isNotBlank()) { Text(stringResource(R.string.opslaan)) } },
        dismissButton = { TextButton(onClick = onAnnuleer) { Text(stringResource(R.string.annuleren)) } }
    )
}

/** Maakt één leesbare melding van de importresultaten. */
private fun importMelding(context: Context, resultaten: List<ImportResultaat>): String {
    val r = context.resources
    val regels = mutableListOf<String>()
    val gelukt = resultaten.count { it is ImportResultaat.Gelukt }
    if (gelukt > 0) regels += r.getQuantityString(R.plurals.import_gelukt, gelukt, gelukt)
    resultaten.filterIsInstance<ImportResultaat.AlAanwezig>().forEach {
        regels += context.getString(R.string.import_al_aanwezig, it.bestaandeTitel)
    }
    resultaten.filterIsInstance<ImportResultaat.Mislukt>().forEach {
        val reden = context.getString(
            when (it.reden) {
                ImportResultaat.Reden.BEVEILIGD -> R.string.import_reden_beveiligd
                ImportResultaat.Reden.ONLEESBAAR -> R.string.import_reden_onleesbaar
                ImportResultaat.Reden.GEEN_RUIMTE -> R.string.import_reden_geen_ruimte
                ImportResultaat.Reden.NIET_TE_OPENEN -> R.string.import_reden_niet_te_openen
            }
        )
        regels += context.getString(R.string.import_mislukt, it.naam, reden)
    }
    return regels.joinToString("\n")
}
