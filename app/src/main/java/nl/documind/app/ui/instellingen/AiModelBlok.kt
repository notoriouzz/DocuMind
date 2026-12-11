package nl.documind.app.ui.instellingen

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
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import nl.documind.app.DocuMindApp
import nl.documind.app.R
import nl.documind.app.ai.LlmEngine
import nl.documind.app.ai.ModelOpslag
import nl.documind.app.ai.ModelStand
import nl.documind.app.ai.ModelToestand

/** Uitslag van "Testen": eerste stukje tekst na [eersteMs], daarna [woordenPerSec]. */
data class Testuitslag(val antwoord: String, val eersteMs: Long, val woordenPerSec: Double)

class AiModelViewModel(private val llm: LlmEngine, private val opslag: ModelOpslag) : ViewModel() {
    val toestand: StateFlow<ModelToestand> = llm.toestand

    /** Grootte van het geïmporteerde model in bytes (0 = geen). */
    private val _grootte = MutableStateFlow(opslag.bestand?.length() ?: 0L)
    val grootte: StateFlow<Long> = _grootte.asStateFlow()

    /** Importeren: voortgang 0..1, of null als er niet geïmporteerd wordt. */
    private val _import = MutableStateFlow<Float?>(null)
    val import: StateFlow<Float?> = _import.asStateFlow()

    private val _melding = MutableStateFlow<String?>(null)
    val melding: StateFlow<String?> = _melding.asStateFlow()

    private val _test = MutableStateFlow<Testuitslag?>(null)
    val test: StateFlow<Testuitslag?> = _test.asStateFlow()
    private val _testBezig = MutableStateFlow(false)
    val testBezig: StateFlow<Boolean> = _testBezig.asStateFlow()

    private var importTaak: Job? = null

    fun importeer(uri: Uri, teksten: Teksten) {
        if (importTaak?.isActive == true) return
        importTaak = viewModelScope.launch {
            llm.ontlaad()
            _import.value = 0f
            _melding.value = null
            val r = opslag.importeer(uri) { klaar, totaal -> if (totaal > 0) _import.value = klaar.toFloat() / totaal }
            _import.value = null
            _melding.value = when (r) {
                ModelOpslag.Resultaat.Gelukt -> teksten.gelukt
                ModelOpslag.Resultaat.GeenModel -> teksten.geenModel
                is ModelOpslag.Resultaat.TeWeinigRuimte -> teksten.teWeinigRuimte(r.nodig, r.vrij)
                is ModelOpslag.Resultaat.Fout -> teksten.fout(r.melding)
            }
            _grootte.value = opslag.bestand?.length() ?: 0L
            _test.value = null
            llm.modelGewijzigd()
        }
    }

    fun annuleerImport() { importTaak?.cancel(); _import.value = null }

    /** Laadt het model en laat het een korte vraag beantwoorden; meet de snelheid. */
    fun test() {
        if (_testBezig.value) return
        viewModelScope.launch {
            _testBezig.value = true
            _test.value = null
            _melding.value = null
            try {
                if (!llm.laad()) return@launch
                val start = System.currentTimeMillis()
                var eerste = 0L
                val tekst = StringBuilder()
                llm.antwoord(TESTVRAAG, systeem = SYSTEEM).collect { stukje ->
                    if (eerste == 0L) eerste = System.currentTimeMillis()
                    tekst.append(stukje)
                    _test.value = Testuitslag(tekst.toString(), eerste - start, 0.0)
                }
                val duur = (System.currentTimeMillis() - eerste).coerceAtLeast(1) / 1000.0
                val woorden = tekst.split(Regex("\\s+")).count { it.isNotBlank() }
                _test.value = Testuitslag(tekst.toString().trim(), eerste - start, woorden / duur)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                _melding.value = e.message ?: e.javaClass.simpleName
            } finally {
                _testBezig.value = false
            }
        }
    }

    fun ontlaad() { viewModelScope.launch { llm.ontlaad() } }

    fun verwijder() {
        viewModelScope.launch {
            llm.ontlaad()
            opslag.verwijder()
            _grootte.value = 0L
            _test.value = null
            llm.modelGewijzigd()
        }
    }

    /** Meldingen in de taal van de app (uit strings.xml). */
    class Teksten(
        val gelukt: String,
        val geenModel: String,
        val teWeinigRuimte: (Long, Long) -> String,
        val fout: (String) -> String,
    )

    companion object {
        const val SYSTEEM = "Je bent DocuMind, een behulpzame assistent. Antwoord altijd in het Nederlands, kort en duidelijk."
        const val TESTVRAAG = "Leg in twee zinnen uit wat een omgevingsvergunning is."

        val Factory = viewModelFactory {
            initializer {
                val c = (this[APPLICATION_KEY] as DocuMindApp).container
                AiModelViewModel(c.llmEngine, c.modelOpslag)
            }
        }
    }
}

/** Inhoud van het blok "AI-model" in Instellingen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiModelBlok(viewModel: AiModelViewModel = viewModel(factory = AiModelViewModel.Factory)) {
    val context = LocalContext.current
    val resources = androidx.compose.ui.platform.LocalResources.current
    val toestand by viewModel.toestand.collectAsStateWithLifecycle()
    val grootte by viewModel.grootte.collectAsStateWithLifecycle()
    val import by viewModel.import.collectAsStateWithLifecycle()
    val melding by viewModel.melding.collectAsStateWithLifecycle()
    val test by viewModel.test.collectAsStateWithLifecycle()
    val testBezig by viewModel.testBezig.collectAsStateWithLifecycle()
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
        val status = when (toestand.stand) {
            ModelStand.GEEN_MODEL -> stringResource(R.string.model_status_geen)
            ModelStand.NIET_GELADEN -> stringResource(R.string.model_status_niet_geladen, mb(grootte))
            ModelStand.LADEN -> stringResource(R.string.model_status_laden)
            ModelStand.KLAAR -> stringResource(R.string.model_status_klaar, toestand.rekenaar ?: "?", (toestand.laadtijdMs ?: 0) / 1000.0)
            ModelStand.FOUT -> stringResource(R.string.model_status_fout, toestand.fout ?: "?")
        }
        Text(status, style = MaterialTheme.typography.bodyMedium)
        if (toestand.stand == ModelStand.LADEN) LinearProgressIndicator(Modifier.fillMaxWidth())

        val i = import
        if (i != null) {
            Text(stringResource(R.string.model_importeren_bezig, (i * 100).toInt()), style = MaterialTheme.typography.bodySmall)
            LinearProgressIndicator(progress = { i }, modifier = Modifier.fillMaxWidth())
            TextButton(onClick = viewModel::annuleerImport) { Text(stringResource(R.string.annuleren)) }
        }
        melding?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }

        test?.let { t ->
            Text(stringResource(R.string.model_test_vraag, AiModelViewModel.TESTVRAAG), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(t.antwoord, style = MaterialTheme.typography.bodyMedium)
            if (t.woordenPerSec > 0) {
                Text(stringResource(R.string.model_test_snelheid, t.eersteMs / 1000.0, t.woordenPerSec), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (import == null) {
                // Zonder model is importeren de hoofdactie (gevulde knop); met model een gewone knop
                val tekst = stringResource(if (grootte > 0) R.string.model_vervangen else R.string.model_importeren)
                if (grootte > 0) OutlinedButton(onClick = { kiezer.launch(arrayOf("*/*")) }) { Text(tekst) }
                else Button(onClick = { kiezer.launch(arrayOf("*/*")) }) { Text(tekst) }
            }
            if (grootte > 0 && import == null) {
                OutlinedButton(onClick = viewModel::test, enabled = !testBezig && toestand.stand != ModelStand.LADEN) { Text(stringResource(R.string.model_testen)) }
                if (toestand.stand == ModelStand.KLAAR) OutlinedButton(onClick = viewModel::ontlaad, enabled = !testBezig) { Text(stringResource(R.string.model_uit_geheugen)) }
                TextButton(onClick = { verwijderVragen = true }) { Text(stringResource(R.string.verwijderen), color = MaterialTheme.colorScheme.error) }
            }
        }
        Text(stringResource(R.string.model_uitleg), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
