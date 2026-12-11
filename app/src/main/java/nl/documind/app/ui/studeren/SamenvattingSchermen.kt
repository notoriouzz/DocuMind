package nl.documind.app.ui.studeren

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import nl.documind.app.R
import nl.documind.app.ai.Gesprekregels
import nl.documind.app.ai.ModelStand
import nl.documind.app.data.db.SamenvattingEntity
import nl.documind.app.rag.Bronvraag
import nl.documind.app.study.Samenvatter
import nl.documind.app.ui.Delen
import nl.documind.app.ui.chat.GeenModelKaart
import nl.documind.app.ui.documenten.BevestigDialoog
import nl.documind.app.ui.instellingen.Uitklapkaart

/** Kies een document om samen te vatten. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SamenvattingenScherm(
    onTerug: () -> Unit,
    onOpen: (documentId: Long) -> Unit,
    viewModel: SamenvattingenViewModel = viewModel(factory = SamenvattingenViewModel.Factory),
) {
    val regels by viewModel.regels.collectAsStateWithLifecycle()
    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.samenvattingen)) }, navigationIcon = { Terugknop(onTerug) }) }) { binnen ->
        LazyColumn(Modifier.padding(binnen).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val lijst = regels ?: return@LazyColumn
            item {
                Text(
                    stringResource(if (lijst.isEmpty()) R.string.samenvattingen_geen_documenten else R.string.samenvattingen_kies),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            items(lijst, key = { it.document.id }) { r ->
                ElevatedCard(onClick = { onOpen(r.document.id) }, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(r.document.titel, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(
                                stringResource(
                                    when (r.klaar) {
                                        true -> R.string.samenvatting_stand_klaar
                                        false -> R.string.samenvatting_stand_deels
                                        null -> R.string.samenvatting_stand_geen
                                    }
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (r.klaar == true) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(painterResource(R.drawable.ic_verder), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

/** Van kort naar uitgebreid: het hele document, daaronder per hoofdstuk, en daarbinnen per deel. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SamenvattingScherm(
    onTerug: () -> Unit,
    onInstellingen: () -> Unit,
    onPagina: (documentId: Long, pagina: Int) -> Unit,
    viewModel: SamenvattingViewModel = viewModel(factory = SamenvattingViewModel.Factory),
) {
    val document by viewModel.document.collectAsStateWithLifecycle()
    val alles by viewModel.samenvattingen.collectAsStateWithLifecycle()
    val werk by viewModel.werk.collectAsStateWithLifecycle()
    val model by viewModel.model.collectAsStateWithLifecycle()
    val minuten by viewModel.minuten.collectAsStateWithLifecycle()
    var wissen by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val titel = document?.titel.orEmpty()

    val lijst = alles.orEmpty()
    val kort = lijst.firstOrNull { it.laag == Samenvatter.DOCUMENT }
    val hoofdstukken = lijst.filter { it.laag == Samenvatter.HOOFDSTUK }
    val delen = lijst.filter { it.laag == Samenvatter.DEEL_LAAG }.groupBy { it.hoofdstuk }
    val naar = { pagina: Int -> onPagina(viewModel.documentId, pagina) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.samenvatting)) },
                navigationIcon = { Terugknop(onTerug) },
                actions = {
                    if (kort != null) IconButton(onClick = { Delen.tekst(context, titel, alsTekst(titel, kort, hoofdstukken)) }) {
                        Icon(painterResource(R.drawable.ic_delen), stringResource(R.string.delen))
                    }
                    if (lijst.isNotEmpty() && !werk.bezig) IconButton(onClick = { wissen = true }) {
                        Icon(painterResource(R.drawable.ic_prullenbak), stringResource(R.string.verwijderen))
                    }
                },
            )
        },
    ) { binnen ->
        LazyColumn(Modifier.padding(binnen).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (alles == null) return@LazyColumn
            item { Text(titel, style = MaterialTheme.typography.titleLarge) }

            if (kort != null) item(key = "kort") {
                ElevatedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.samenvatting_kort), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        Tekst(kort.tekst)
                        Text(stringResource(R.string.samenvatting_controleer), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            else item(key = "maken") {
                when {
                    werk.bezig -> Voortgang(werk, viewModel::stop)
                    model.stand == ModelStand.GEEN_MODEL -> GeenModelKaart(onInstellingen)
                    else -> Maken(minuten, begonnen = lijst.isNotEmpty(), werk.fout, viewModel::start)
                }
            }

            // Eén hoofdstuk zonder delen is hetzelfde als de korte samenvatting
            if (hoofdstukken.size > 1 || delen.isNotEmpty()) {
                item { Text(stringResource(R.string.samenvatting_per_hoofdstuk), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 10.dp)) }
                items(hoofdstukken, key = { "h${it.volgorde}" }) { h ->
                    Uitklapkaart(h.titel.ifEmpty { Bronvraag.paginaLabel(h.paginaVan, h.paginaTot) }) {
                        Tekst(h.tekst)
                        Paginaknop(h, naar)
                        delen[h.volgorde]?.let { d ->
                            HorizontalDivider()
                            Text(stringResource(R.string.samenvatting_uitgebreid), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            d.forEach { deel -> Paginaknop(deel, naar); Tekst(deel.tekst) }
                        }
                    }
                }
            }
        }
    }

    if (wissen) BevestigDialoog(
        titel = stringResource(R.string.samenvatting_wissen_titel), tekst = stringResource(R.string.samenvatting_wissen_uitleg),
        knop = stringResource(R.string.verwijderen), onBevestig = { viewModel.wis(); wissen = false }, onAnnuleer = { wissen = false },
    )
}

@Composable
private fun Maken(minuten: Int?, begonnen: Boolean, fout: String?, onStart: () -> Unit) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (fout != null) Text(stringResource(R.string.samenvatting_mislukt, fout), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            if (minuten == null) Text(stringResource(R.string.samenvatting_wacht_op_tekst), style = MaterialTheme.typography.bodyMedium)
            else {
                Text(stringResource(R.string.samenvatting_intro), style = MaterialTheme.typography.bodyMedium)
                if (!begonnen) Text(pluralStringResource(R.plurals.samenvatting_duur, minuten, minuten), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(onClick = onStart) { Text(stringResource(if (begonnen) R.string.samenvatting_verder else R.string.samenvatting_maken)) }
            }
        }
    }
}

@Composable
private fun Voortgang(werk: SamenvatWerk, onStop: () -> Unit) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.samenvatting_bezig), style = MaterialTheme.typography.titleMedium)
            if (werk.totaal > 0) {
                LinearProgressIndicator(progress = { werk.klaar.toFloat() / werk.totaal }, modifier = Modifier.fillMaxWidth())
                Text(stringResource(R.string.samenvatting_voortgang, (werk.klaar + 1).coerceAtMost(werk.totaal), werk.totaal), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else LinearProgressIndicator(Modifier.fillMaxWidth())
            OutlinedButton(onClick = onStop) {
                Icon(painterResource(R.drawable.ic_stop), null, Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.chat_stop))
            }
        }
    }
}

@Composable
private fun Tekst(tekst: String) {
    SelectionContainer { Text(Gesprekregels.opmaak(tekst), style = MaterialTheme.typography.bodyLarge) }
}

@Composable
private fun Paginaknop(s: SamenvattingEntity, naar: (Int) -> Unit) {
    AssistChip(
        onClick = { naar(s.paginaVan) },
        label = { Text(Bronvraag.paginaLabel(s.paginaVan, s.paginaTot)) },
        leadingIcon = { Icon(painterResource(R.drawable.ic_onderdeel_documenten), null, Modifier.size(16.dp)) },
    )
}

@Composable
private fun Terugknop(onTerug: () -> Unit) {
    IconButton(onClick = onTerug) { Icon(painterResource(R.drawable.ic_terug), stringResource(R.string.terug)) }
}

/** Om te delen: kort, en daarna per hoofdstuk. */
private fun alsTekst(titel: String, kort: SamenvattingEntity, hoofdstukken: List<SamenvattingEntity>): String = buildString {
    append(titel).append("\n\n").append(kort.tekst)
    if (hoofdstukken.size > 1) hoofdstukken.forEach { h ->
        val pagina = Bronvraag.paginaLabel(h.paginaVan, h.paginaTot)
        append("\n\n").append(if (h.titel.isEmpty()) pagina else "${h.titel} ($pagina)").append('\n').append(h.tekst)
    }
}
