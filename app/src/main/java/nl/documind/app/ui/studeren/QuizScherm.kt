package nl.documind.app.ui.studeren

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.toRoute
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import nl.documind.app.DocuMindApp
import nl.documind.app.R
import nl.documind.app.data.db.KaartjeEntity
import nl.documind.app.navigation.Quiz
import nl.documind.app.study.Kaartjes
import nl.documind.app.study.Quizronde
import nl.documind.app.study.Quizvraag

/** Eén quizronde over een stapel. De score van een hele ronde wordt bewaard, die van "Fouten opnieuw" niet. */
class QuizViewModel(savedStateHandle: SavedStateHandle, private val kaartjes: Kaartjes) : ViewModel() {
    private val id = savedStateHandle.toRoute<Quiz>().stapelId
    private var alleFouten = false

    /** null = nog niet geladen; leeg = te weinig kaartjes. */
    var vragen by mutableStateOf<List<Quizvraag>?>(null)
        private set
    var nummer by mutableIntStateOf(0)
        private set
    var gekozen by mutableStateOf<String?>(null)
        private set
    var fouten by mutableStateOf(emptyList<KaartjeEntity>())
        private set
    var naam by mutableStateOf("")
        private set
    var documentId: Long? = null
        private set

    val klaar: Boolean get() = vragen?.let { it.isNotEmpty() && nummer == it.size } == true

    init { nieuweRonde() }

    fun nieuweRonde(alleenFouten: Boolean = false) {
        val over = fouten.map { it.id }
        viewModelScope.launch {
            val stapel = kaartjes.volgKaartjes(id).first()
            kaartjes.volgStapel(id).first()?.let { naam = it.stapel.naam; documentId = it.stapel.documentId }
            alleFouten = alleenFouten
            nummer = 0
            gekozen = null
            fouten = emptyList()
            vragen = Quizronde.maak(stapel, if (alleenFouten) stapel.filter { it.id in over } else stapel)
        }
    }

    fun kies(optie: String) {
        val vraag = vragen?.getOrNull(nummer) ?: return
        if (gekozen != null) return
        gekozen = optie
        if (optie != vraag.kaartje.antwoord) fouten = fouten + vraag.kaartje
    }

    fun volgende() {
        val totaal = vragen?.size ?: return
        if (gekozen == null) return // dubbele tik
        gekozen = null
        nummer++
        if (nummer == totaal && !alleFouten) viewModelScope.launch { kaartjes.bewaarScore(id, (totaal - fouten.size) * 100 / totaal) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { QuizViewModel(createSavedStateHandle(), (this[APPLICATION_KEY] as DocuMindApp).container.kaartjes) }
        }
    }
}

/** Eén meerkeuzevraag tegelijk; na een tik meteen goed of fout, met de zin uit het document. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuizScherm(
    onTerug: () -> Unit,
    onPagina: (documentId: Long, pagina: Int) -> Unit,
    viewModel: QuizViewModel = viewModel(factory = QuizViewModel.Factory),
) {
    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.quiz)) }, navigationIcon = { Terugknop(onTerug) }) }) { binnen ->
        val vragen = viewModel.vragen ?: return@Scaffold
        Column(Modifier.padding(binnen).fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when {
                vragen.isEmpty() -> {
                    Grijs(stringResource(R.string.quiz_te_klein))
                    Button(onClick = onTerug) { Text(stringResource(R.string.terug)) }
                }
                viewModel.klaar -> Uitslag(viewModel, vragen.size, onPagina)
                else -> {
                    val vraag = vragen[viewModel.nummer]
                    LinearProgressIndicator(progress = { viewModel.nummer.toFloat() / vragen.size }, modifier = Modifier.fillMaxWidth())
                    Grijs(stringResource(R.string.quiz_vraag, viewModel.nummer + 1, vragen.size))
                    key(viewModel.nummer) { // volgende vraag begint weer bovenaan
                        val plek = rememberScrollState()
                        LaunchedEffect(viewModel.gekozen) { // de bron in beeld halen
                            if (viewModel.gekozen != null) { withFrameNanos { }; plek.animateScrollTo(plek.maxValue) }
                        }
                        Column(Modifier.weight(1f).verticalScroll(plek), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(vraag.kaartje.vraag, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 6.dp))
                            vraag.opties.forEach { Optie(it, vraag.kaartje.antwoord, viewModel.gekozen) { viewModel.kies(it) } }
                            if (viewModel.gekozen != null) Bron(vraag.kaartje) { viewModel.documentId?.let { onPagina(it, vraag.kaartje.paginaNr) } }
                        }
                    }
                    if (viewModel.gekozen != null) Button(onClick = viewModel::volgende, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                        Text(stringResource(if (viewModel.nummer == vragen.lastIndex) R.string.quiz_uitslag_knop else R.string.quiz_volgende))
                    }
                }
            }
        }
    }
}

/** Eén antwoord. Goed en fout hebben naast een kleur ook een pictogram. */
@Composable
private fun Optie(tekst: String, goede: String, gekozen: String?, onKies: () -> Unit) {
    val kleuren = MaterialTheme.colorScheme
    val goed = gekozen != null && tekst == goede
    val fout = gekozen == tekst && !goed
    Surface(
        onClick = onKies, enabled = gekozen == null, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
        color = if (goed) kleuren.primaryContainer else if (fout) kleuren.errorContainer else kleuren.surface,
        border = BorderStroke(1.dp, if (goed) kleuren.primary else if (fout) kleuren.error else kleuren.outlineVariant),
    ) {
        Row(Modifier.heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(tekst, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            if (goed) Icon(painterResource(R.drawable.ic_vinkje), stringResource(R.string.quiz_goed), Modifier.padding(start = 12.dp))
            if (fout) Icon(painterResource(R.drawable.ic_sluiten), stringResource(R.string.quiz_fout), Modifier.padding(start = 12.dp))
        }
    }
}

/** De score, de vragen die fout gingen met het goede antwoord, en nog een ronde. */
@Composable
private fun Uitslag(viewModel: QuizViewModel, totaal: Int, onPagina: (Long, Int) -> Unit) {
    val fouten = viewModel.fouten
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.quiz_uitslag, totaal - fouten.size, totaal), style = MaterialTheme.typography.headlineMedium)
        Grijs(viewModel.naam)
        Button(onClick = { viewModel.nieuweRonde() }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.quiz_nieuwe_ronde)) }
        if (fouten.isEmpty()) { Text(stringResource(R.string.quiz_alles_goed)); return@Column }
        OutlinedButton(onClick = { viewModel.nieuweRonde(alleenFouten = true) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.quiz_fouten_opnieuw)) }
        Text(stringResource(R.string.quiz_nalezen), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
        fouten.forEach { k ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(k.vraag, style = MaterialTheme.typography.titleSmall)
                Text(k.antwoord, style = MaterialTheme.typography.bodyMedium)
                Bron(k) { viewModel.documentId?.let { onPagina(it, k.paginaNr) } }
                HorizontalDivider()
            }
        }
    }
}
