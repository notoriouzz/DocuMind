package nl.documind.app.ui.instellingen

import android.app.Application
import android.net.Uri
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import nl.documind.app.DocuMindApp
import nl.documind.app.R
import nl.documind.app.ai.ModelOpslag
import nl.documind.app.ai.ZoekModel
import nl.documind.app.data.db.VectorDao
import nl.documind.app.work.TekstLeesWorker

/** Zoekmodel (5.7): importeren/verwijderen; na import rekent de achtergrondtaak de vectoren uit. */
class ZoekModelViewModel(
    private val app: Application,
    private val model: ZoekModel,
    private val vectoren: VectorDao,
) : ViewModel() {
    private val _grootte = MutableStateFlow(model.opslag.bestand?.length() ?: 0L)
    val grootte: StateFlow<Long> = _grootte.asStateFlow()

    /** (stukken met vector, alle stukken) */
    val voortgang: StateFlow<Pair<Int, Int>> = combine(vectoren.volgAantal(), vectoren.volgAantalStukken()) { a, b -> a to b }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0 to 0)

    private val _import = MutableStateFlow<Float?>(null)
    val import: StateFlow<Float?> = _import.asStateFlow()
    private val _melding = MutableStateFlow<String?>(null)
    val melding: StateFlow<String?> = _melding.asStateFlow()
    private var importTaak: Job? = null

    fun importeer(uri: Uri, teksten: AiModelViewModel.Teksten) {
        if (importTaak?.isActive == true) return
        importTaak = viewModelScope.launch {
            model.modelGewijzigd()
            _import.value = 0f
            _melding.value = null
            val r = model.opslag.importeer(uri) { klaar, totaal -> if (totaal > 0) _import.value = klaar.toFloat() / totaal }
            _import.value = null
            _melding.value = when (r) {
                ModelOpslag.Resultaat.Gelukt -> teksten.gelukt
                ModelOpslag.Resultaat.GeenModel -> teksten.geenModel
                is ModelOpslag.Resultaat.TeWeinigRuimte -> teksten.teWeinigRuimte(r.nodig, r.vrij)
                is ModelOpslag.Resultaat.Fout -> teksten.fout(r.melding)
            }
            _grootte.value = model.opslag.bestand?.length() ?: 0L
            if (r == ModelOpslag.Resultaat.Gelukt) {
                vectoren.wisAlles() // ander model = andere getallen
                model.modelGewijzigd()
                TekstLeesWorker.start(app)
            }
        }
    }

    fun annuleerImport() { importTaak?.cancel(); _import.value = null }

    fun verwijder() {
        viewModelScope.launch {
            model.modelGewijzigd()
            model.opslag.verwijder()
            vectoren.wisAlles()
            _grootte.value = 0L
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as DocuMindApp
                ZoekModelViewModel(app, app.container.zoekModel, app.container.vectorDao)
            }
        }
    }
}

/** Inhoud van het blok "Zoeken op betekenis" in Instellingen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ZoekModelBlok(viewModel: ZoekModelViewModel = viewModel(factory = ZoekModelViewModel.Factory)) {
    val context = LocalContext.current
    val resources = androidx.compose.ui.platform.LocalResources.current
    val grootte by viewModel.grootte.collectAsStateWithLifecycle()
    val voortgang by viewModel.voortgang.collectAsStateWithLifecycle()
    val import by viewModel.import.collectAsStateWithLifecycle()
    val melding by viewModel.melding.collectAsStateWithLifecycle()
    var verwijderVragen by rememberSaveable { mutableStateOf(false) }

    fun mb(b: Long) = Formatter.formatShortFileSize(context, b)
    val teksten = AiModelViewModel.Teksten(
        gelukt = stringResource(R.string.model_import_gelukt),
        geenModel = stringResource(R.string.model_geen_model),
        teWeinigRuimte = { nodig, vrij -> resources.getString(R.string.model_te_weinig_ruimte, mb(nodig), mb(vrij)) },
        fout = { resources.getString(R.string.model_fout, it) },
    )
    val kiezer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importeer(uri, teksten)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val (klaar, alle) = voortgang
        Text(
            if (grootte == 0L) stringResource(R.string.zoekmodel_status_geen)
            else stringResource(R.string.zoekmodel_status, mb(grootte), klaar, alle),
            style = MaterialTheme.typography.bodyMedium,
        )
        if (grootte > 0 && alle > 0 && klaar < alle) LinearProgressIndicator(progress = { klaar.toFloat() / alle }, modifier = Modifier.fillMaxWidth())

        val i = import
        if (i != null) {
            Text(stringResource(R.string.model_importeren_bezig, (i * 100).toInt()), style = MaterialTheme.typography.bodySmall)
            LinearProgressIndicator(progress = { i }, modifier = Modifier.fillMaxWidth())
            TextButton(onClick = viewModel::annuleerImport) { Text(stringResource(R.string.annuleren)) }
        }
        melding?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (import == null) {
                val tekst = stringResource(if (grootte > 0) R.string.model_vervangen else R.string.zoekmodel_importeren)
                if (grootte > 0) OutlinedButton(onClick = { kiezer.launch(arrayOf("*/*")) }) { Text(tekst) }
                else Button(onClick = { kiezer.launch(arrayOf("*/*")) }) { Text(tekst) }
                if (grootte > 0) TextButton(onClick = { verwijderVragen = true }) { Text(stringResource(R.string.verwijderen), color = MaterialTheme.colorScheme.error) }
            }
        }
        Text(stringResource(R.string.zoekmodel_uitleg), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    if (verwijderVragen) {
        AlertDialog(
            onDismissRequest = { verwijderVragen = false },
            title = { Text(stringResource(R.string.model_verwijderen_titel)) },
            text = { Text(stringResource(R.string.model_verwijderen_uitleg, mb(grootte))) },
            confirmButton = { TextButton(onClick = { verwijderVragen = false; viewModel.verwijder() }) { Text(stringResource(R.string.verwijderen), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { verwijderVragen = false }) { Text(stringResource(R.string.annuleren)) } },
        )
    }
}
