package nl.documind.app.ui.studeren

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import nl.documind.app.R
import nl.documind.app.ui.groteLetters
import nl.documind.app.data.db.KaartjeEntity
import nl.documind.app.rag.Bronvraag
import nl.documind.app.study.Beoordeling
import nl.documind.app.study.Fsrs
import nl.documind.app.study.Quizronde
import nl.documind.app.ui.documenten.BevestigDialoog
import nl.documind.app.ui.documenten.NaamDialoog
import kotlin.math.roundToInt

/** Alle stapels, met bovenaan één knop om alles te oefenen wat vandaag aan de beurt is. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlashcardsScherm(
    onTerug: () -> Unit,
    onOpen: (id: Long) -> Unit,
    onOefenen: () -> Unit,
    onNieuw: (documentId: Long) -> Unit,
    viewModel: FlashcardsViewModel = viewModel(factory = FlashcardsViewModel.Factory),
) {
    val stapels by viewModel.stapels.collectAsStateWithLifecycle()
    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(if (viewModel.quiz) R.string.quiz else R.string.flashcards)) }, navigationIcon = { Terugknop(onTerug) }) },
        floatingActionButton = {
            FloatingActionButton(onClick = { onNieuw(viewModel.documentId) }) { Icon(painterResource(R.drawable.ic_toevoegen), stringResource(R.string.flashcards_nieuw)) }
        },
    ) { binnen ->
        val lijst = stapels ?: return@Scaffold
        LazyColumn(Modifier.padding(binnen).fillMaxSize(), contentPadding = PaddingValues(bottom = 88.dp)) {
            if (lijst.isEmpty()) item { Grijs(stringResource(if (viewModel.quiz) R.string.quiz_leeg else R.string.flashcards_leeg), Modifier.padding(16.dp)) }
            val samen = lijst.sumOf { it.aanDeBeurt }
            // Bij één document of één stapel is er niets samen te voegen: dan oefen je vanuit de stapel zelf
            if (!viewModel.quiz && viewModel.documentId == 0L && lijst.size > 1 && samen > 0) item {
                Button(onClick = onOefenen, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) { Text(stringResource(R.string.oefenen_alles, samen)) }
            }
            items(lijst, key = { it.stapel.id }) { s ->
                Row(
                    Modifier.fillMaxWidth().clickable(role = Role.Button) { onOpen(s.stapel.id) }.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(s.stapel.naam, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Grijs(pluralStringResource(R.plurals.kaartjes, s.totaal, s.totaal) + " · " + s.document, maxRegels = 2)
                    }
                    val label = when {
                        viewModel.quiz -> s.stapel.score?.let { stringResource(R.string.quiz_laatst, it) }
                        !s.stapel.klaar -> stringResource(R.string.samenvatting_niet_af)
                        s.aanDeBeurt > 0 -> stringResource(R.string.kaartjes_te_doen, s.aanDeBeurt)
                        else -> null
                    }
                    if (label != null) Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 12.dp))
                }
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            }
        }
    }
}

/** De kaartjes van één stapel; tik op een kaartje om het te verbeteren of te verwijderen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StapelScherm(
    onTerug: () -> Unit,
    onOefenen: (id: Long) -> Unit,
    onQuiz: (id: Long) -> Unit,
    onPagina: (documentId: Long, pagina: Int) -> Unit,
    viewModel: StapelViewModel = viewModel(factory = StapelViewModel.Factory),
) {
    val regel by viewModel.regel.collectAsStateWithLifecycle()
    val kaartjes by viewModel.lijst.collectAsStateWithLifecycle()
    val werk by viewModel.werk.collectAsStateWithLifecycle()
    var menu by rememberSaveable { mutableStateOf(false) }
    var hernoemen by rememberSaveable { mutableStateOf(false) }
    var wissen by rememberSaveable { mutableStateOf(false) }
    var gekozen by rememberSaveable { mutableStateOf<Long?>(null) }
    val r = regel

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(r?.stapel?.naam.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { Terugknop(onTerug) },
                actions = {
                    IconButton(onClick = { menu = true }) { Icon(painterResource(R.drawable.ic_meer), stringResource(R.string.meer_opties, r?.stapel?.naam.orEmpty())) }
                    DropdownMenu(menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.samenvatting_naam_wijzigen)) }, leadingIcon = { Icon(painterResource(R.drawable.ic_bewerken), null) }, onClick = { menu = false; hernoemen = true })
                        DropdownMenuItem(text = { Text(stringResource(R.string.verwijderen)) }, leadingIcon = { Icon(painterResource(R.drawable.ic_prullenbak), null) }, onClick = { menu = false; wissen = true })
                    }
                },
            )
        },
    ) { binnen ->
        if (r == null) return@Scaffold
        LazyColumn(Modifier.padding(binnen).fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Grijs(pluralStringResource(R.plurals.kaartjes, r.totaal, r.totaal) + " · " + r.document, Modifier.padding(vertical = 4.dp))
                    if (!r.stapel.klaar) Voortgang(werk, viewModel::stop, viewModel::verder)
                    if (r.aanDeBeurt > 0) Button(onClick = { onOefenen(viewModel.id) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.oefenen_aantal, r.aanDeBeurt)) }
                    else if (r.stapel.klaar) Grijs(volgendeKeer(kaartjes))
                    if (r.totaal >= Quizronde.MIN_KAARTJES) OutlinedButton(onClick = { onQuiz(viewModel.id) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.quiz) + r.stapel.score?.let { " · " + stringResource(R.string.quiz_laatst, it) }.orEmpty())
                    }
                }
            }
            items(kaartjes, key = { it.id }) { k ->
                Column(Modifier.fillMaxWidth().clickable(role = Role.Button) { gekozen = k.id }.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Text(k.vraag, style = MaterialTheme.typography.titleSmall)
                    Grijs(k.antwoord)
                }
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            }
        }
    }

    kaartjes.firstOrNull { it.id == gekozen }?.let { k ->
        KaartjeDialoog(
            k, onSluit = { gekozen = null },
            onPagina = { gekozen = null; if (r != null) onPagina(r.stapel.documentId, k.paginaNr) },
            onBewaar = { v, a -> gekozen = null; viewModel.wijzig(k, v, a) },
            onVerwijder = { gekozen = null; viewModel.verwijder(k) },
        )
    }
    if (hernoemen && r != null) NaamDialoog(
        titel = stringResource(R.string.samenvatting_naam_wijzigen), label = stringResource(R.string.naam), begin = r.stapel.naam,
        onBevestig = { viewModel.hernoem(it); hernoemen = false }, onAnnuleer = { hernoemen = false },
    )
    if (wissen) BevestigDialoog(
        titel = stringResource(R.string.flashcards_wissen_titel), tekst = stringResource(R.string.flashcards_wissen_uitleg),
        knop = stringResource(R.string.verwijderen), onBevestig = { wissen = false; viewModel.verwijderStapel(onTerug) }, onAnnuleer = { wissen = false },
    )
}

@Composable
private fun volgendeKeer(kaartjes: List<KaartjeEntity>): String {
    val eerste = kaartjes.minOfOrNull { it.geheugen.volgende } ?: return stringResource(R.string.flashcards_geen)
    return stringResource(R.string.oefenen_volgende_keer, wachttijd(eerste - System.currentTimeMillis()))
}

/** Vraag en antwoord verbeteren, de bron nalezen, of het kaartje weggooien. */
@Composable
private fun KaartjeDialoog(k: KaartjeEntity, onSluit: () -> Unit, onPagina: () -> Unit, onBewaar: (String, String) -> Unit, onVerwijder: () -> Unit) {
    var vraag by rememberSaveable { mutableStateOf(k.vraag) }
    var antwoord by rememberSaveable { mutableStateOf(k.antwoord) }
    AlertDialog(
        onDismissRequest = onSluit,
        title = { Text(stringResource(R.string.kaartje_wijzigen)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(vraag, { vraag = it }, label = { Text(stringResource(R.string.kaartje_vraag)) })
                OutlinedTextField(antwoord, { antwoord = it }, label = { Text(stringResource(R.string.kaartje_antwoord)) })
                Bron(k, onPagina)
            }
        },
        confirmButton = { TextButton(onClick = { onBewaar(vraag, antwoord) }, enabled = vraag.isNotBlank() && antwoord.isNotBlank()) { Text(stringResource(R.string.opslaan)) } },
        dismissButton = { TextButton(onClick = onVerwijder) { Text(stringResource(R.string.verwijderen), color = MaterialTheme.colorScheme.error) } },
    )
}

/** De letterlijke zin uit het document, met een tik naar de pagina. */
@Composable
internal fun Bron(k: KaartjeEntity, onPagina: () -> Unit) {
    Column {
        if (k.bronzin.isNotEmpty()) Text("“${k.bronzin}”", style = MaterialTheme.typography.bodySmall, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            Bronvraag.paginaLabel(k.paginaNr, k.paginaNr), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.clickable(role = Role.Button, onClick = onPagina).padding(vertical = 8.dp)
        )
    }
}

/** Eén kaartje tegelijk: eerst de vraag, dan het antwoord, dan zeggen hoe goed je het wist. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OefenScherm(
    onTerug: () -> Unit,
    onPagina: (documentId: Long, pagina: Int) -> Unit,
    viewModel: OefenViewModel = viewModel(factory = OefenViewModel.Factory),
) {
    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.oefenen)) }, navigationIcon = { Terugknop(onTerug) }) }) { binnen ->
        val rij = viewModel.rij ?: return@Scaffold
        val huidig = rij.firstOrNull()
        Column(Modifier.padding(binnen).fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            LinearProgressIndicator(progress = { if (rij.isEmpty()) 1f else viewModel.gedaan.toFloat() / (viewModel.gedaan + rij.size) }, modifier = Modifier.fillMaxWidth())
            if (huidig == null) {
                Text(stringResource(R.string.oefenen_klaar), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 16.dp))
                Grijs(stringResource(R.string.oefenen_klaar_uitleg))
                Button(onClick = onTerug) { Text(stringResource(R.string.terug)) }
                return@Column
            }
            Grijs(pluralStringResource(R.plurals.kaartjes_nog, rij.size, rij.size))
            ElevatedCard(Modifier.fillMaxWidth().weight(1f)) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(huidig.kaartje.vraag, style = MaterialTheme.typography.titleLarge)
                    if (viewModel.omgedraaid) {
                        HorizontalDivider()
                        Text(huidig.kaartje.antwoord, style = MaterialTheme.typography.bodyLarge)
                        Bron(huidig.kaartje) { onPagina(huidig.documentId, huidig.kaartje.paginaNr) }
                    }
                }
            }
            if (!viewModel.omgedraaid) Button(onClick = viewModel::draaiOm, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text(stringResource(R.string.oefenen_toon)) }
            else {
                Grijs(stringResource(R.string.oefenen_hoe_goed))
                Beoordeling.entries.chunked(if (groteLetters()) 2 else 4).forEach { knoppen -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    knoppen.forEach { b ->
                        FilledTonalButton(onClick = { viewModel.beoordeel(b) }, modifier = Modifier.weight(1f).heightIn(min = 56.dp), contentPadding = PaddingValues(2.dp)) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(stringResource(KNOPPEN[b.ordinal]), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                Text(wachttijd(viewModel.wacht(b)), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        }
                    }
                } }
            }
        }
    }
}

/** In de volgorde van [Beoordeling]. */
private val KNOPPEN = listOf(R.string.oefenen_opnieuw, R.string.oefenen_moeilijk, R.string.oefenen_goed, R.string.oefenen_makkelijk)

/** "10 min", "3 d", "2 mnd": wanneer een kaartje terugkomt. */
@Composable
private fun wachttijd(ms: Long): String {
    val dagen = (ms.toDouble() / Fsrs.DAG).roundToInt()
    val uren = (ms / (60.0 * Fsrs.MINUUT)).roundToInt()
    return when {
        uren < 1 -> stringResource(R.string.tijd_min, (ms.toDouble() / Fsrs.MINUUT).roundToInt().coerceAtLeast(1))
        uren < 20 -> stringResource(R.string.tijd_uur, uren)
        dagen < 60 -> pluralStringResource(R.plurals.tijd_dagen, dagen.coerceAtLeast(1), dagen.coerceAtLeast(1))
        dagen < 700 -> stringResource(R.string.tijd_mnd, (dagen / 30.4).roundToInt())
        else -> stringResource(R.string.tijd_jaar, (dagen / 365.0).roundToInt())
    }
}
