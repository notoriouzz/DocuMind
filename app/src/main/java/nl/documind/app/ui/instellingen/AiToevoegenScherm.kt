package nl.documind.app.ui.instellingen

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.documind.app.R
import nl.documind.app.ui.Kaart

// Vaste versies: precies de bestanden waarmee de app getest is. Een nieuwere versie eerst zelf testen, dan pas hier wijzigen.
internal const val AI_DOWNLOAD =
    "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/0cf3bf1bda4b23e529296ca85ea8ba97807e027c/gemma-4-E2B-it.litertlm?download=true"
internal const val ZOEK_DOWNLOAD =
    "https://huggingface.co/litert-community/embeddinggemma-2-text-270m-litert-lm/resolve/9be6e8b90982095dc05c2bd162e4b954ee4dbac7/embeddinggemma-2-text-270m.litertlm?download=true"
internal const val ZOEK_BYTES = 164_626_432L

internal enum class Soort { AI, ZOEKMODEL, ONBEKEND }

/**
 * Welk model is dit bestand? Aan de grootte, niet aan de naam: sommige browsers bewaren het als "ee3c29….bin".
 * Een half gedownload bestand valt hier meestal ook door de mand.
 */
internal fun soortVan(bytes: Long) = when {
    bytes == ZOEK_BYTES -> Soort.ZOEKMODEL
    bytes >= 2_000_000_000 -> Soort.AI
    else -> Soort.ONBEKEND
}

/** Bestandskiezer die meteen in Downloads begint. */
private class KiesUitDownloads : ActivityResultContracts.OpenMultipleDocuments() {
    override fun createIntent(context: Context, input: Array<String>): Intent = super.createIntent(context, input)
        .putExtra(DocumentsContract.EXTRA_INITIAL_URI, DocumentsContract.buildDocumentUri("com.android.providers.downloads.documents", "downloads"))
}

/** De AI in de app zetten in twee stappen: downloaden met de browser (de app zelf heeft geen internet) en het bestand kiezen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiToevoegenScherm(
    onTerug: () -> Unit,
    ai: AiModelViewModel = viewModel(factory = AiModelViewModel.Factory),
    zoek: ZoekModelViewModel = viewModel(factory = ZoekModelViewModel.Factory),
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val teksten = importTeksten()

    val aiGrootte by ai.grootte.collectAsStateWithLifecycle()
    val zoekGrootte by zoek.grootte.collectAsStateWithLifecycle()
    val aiImport by ai.import.collectAsStateWithLifecycle()
    val zoekImport by zoek.import.collectAsStateWithLifecycle()
    val aiMelding by ai.melding.collectAsStateWithLifecycle()
    val zoekMelding by zoek.melding.collectAsStateWithLifecycle()
    val aiDownload by ai.download.collectAsStateWithLifecycle()
    val zoekDownload by zoek.download.collectAsStateWithLifecycle()
    val bezig = aiImport != null || zoekImport != null

    val kiezer = rememberLauncherForActivityResult(KiesUitDownloads()) { uris ->
        // Van elke soort één: hetzelfde bestand twee keer gedownload hoeft er maar één keer in
        val perSoort = uris.groupBy { soortVan(grootteVan(context, it)) }
        perSoort[Soort.AI]?.let { ai.importeer(it.first(), teksten) }
        perSoort[Soort.ZOEKMODEL]?.let { zoek.importeer(it.first(), teksten) }
        if (Soort.ONBEKEND in perSoort) scope.launch { snackbar.showSnackbar(resources.getString(R.string.ai_onbekend_bestand), duration = SnackbarDuration.Long) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.ai_toevoegen)) },
                navigationIcon = { IconButton(onClick = onTerug) { Icon(painterResource(R.drawable.ic_terug), stringResource(R.string.terug)) } },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { binnen ->
        Column(
            Modifier.padding(binnen).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(R.string.ai_toevoegen_uitleg), style = MaterialTheme.typography.bodyLarge)

            Stap(stringResource(R.string.ai_stap_downloaden), stringResource(R.string.ai_stap_downloaden_uitleg, Formatter.formatShortFileSize(context, ai.vrijeRuimte()))) {
                Bestand(stringResource(R.string.ai_bestand_ai), stringResource(R.string.ai_bestand_ai_uitleg), aiGrootte > 0, aiImport, aiMelding, ai::annuleerImport) { openLink(context, AI_DOWNLOAD) }
                Bestand(stringResource(R.string.ai_bestand_zoek), stringResource(R.string.ai_bestand_zoek_uitleg), zoekGrootte > 0, zoekImport, zoekMelding, zoek::annuleerImport) { openLink(context, ZOEK_DOWNLOAD) }
            }

            if (aiGrootte == 0L || zoekGrootte == 0L) Stap(stringResource(R.string.ai_stap_kiezen), stringResource(R.string.ai_stap_kiezen_uitleg)) {
                Button(onClick = { kiezer.launch(arrayOf("*/*")) }, enabled = !bezig, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.ai_bestand_kiezen)) }
            }

            if (aiGrootte > 0 && !bezig) Text(stringResource(R.string.ai_klaar), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)

            val downloads = listOfNotNull(aiDownload, zoekDownload)
            if (downloads.isNotEmpty() && !bezig) {
                Text(stringResource(R.string.ai_opruimen_uitleg), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            val gelukt = withContext(Dispatchers.IO) { downloads.map { verwijder(context, it) }.all { it } }
                            ai.downloadOpgeruimd(); zoek.downloadOpgeruimd()
                            snackbar.showSnackbar(resources.getString(if (gelukt) R.string.ai_opgeruimd else R.string.ai_opruimen_mislukt))
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.ai_opruimen)) }
            }
        }
    }
}

@Composable
private fun Stap(titel: String, uitleg: String, inhoud: @Composable () -> Unit) {
    Kaart {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(titel, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            Text(uitleg, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            inhoud()
        }
    }
}

/** Eén bestand: downloadknop, voortgang van het toevoegen, of een vinkje als het in de app zit. */
@Composable
private fun Bestand(naam: String, uitleg: String, aanwezig: Boolean, voortgang: Float?, melding: String?, onAnnuleer: () -> Unit, onDownload: () -> Unit) {
    val naamKnop = stringResource(R.string.ai_downloaden_van, naam)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(naam, style = MaterialTheme.typography.titleSmall)
                Text(uitleg, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (aanwezig) Icon(painterResource(R.drawable.ic_vinkje), stringResource(R.string.ai_toegevoegd), tint = MaterialTheme.colorScheme.primary)
            else if (voortgang == null) Button(onClick = onDownload, modifier = Modifier.semantics { contentDescription = naamKnop }) { Text(stringResource(R.string.ai_downloaden)) }
        }
        if (voortgang != null) {
            Text(stringResource(R.string.model_importeren_bezig, (voortgang * 100).toInt()), style = MaterialTheme.typography.bodyMedium)
            LinearProgressIndicator(progress = { voortgang }, modifier = Modifier.fillMaxWidth())
            TextButton(onClick = onAnnuleer) { Text(stringResource(R.string.annuleren)) }
        } else if (!aanwezig && melding != null) Text(melding, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
    }
}

private fun grootteVan(context: Context, uri: Uri): Long =
    context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { if (it.moveToFirst()) it.getLong(0) else 0L } ?: 0L

/** Alleen een bestand dat de gebruiker net zelf koos; de opslag beslist of dat mag. */
private fun verwijder(context: Context, uri: Uri): Boolean =
    try { DocumentsContract.deleteDocument(context.contentResolver, uri) } catch (_: Exception) { false }
