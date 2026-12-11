package nl.documind.app.ui.zoeken

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import nl.documind.app.R
import nl.documind.app.data.ZoekRepository
import nl.documind.app.data.db.Zoektreffer
import nl.documind.app.ui.InstellingenKnop
import nl.documind.app.ui.RuimteVoorPil
import nl.documind.app.ui.documenten.LegeTekst

/** Zoeken in de tekst van alle documenten. Tik op een treffer → viewer op die pagina, met markering. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZoekScherm(
    onOpen: (documentId: Long, pagina: Int, term: String) -> Unit,
    onInstellingen: () -> Unit,
    viewModel: ZoekViewModel = viewModel(factory = ZoekViewModel.Factory),
) {
    val term by viewModel.term.collectAsStateWithLifecycle()
    val uitkomst by viewModel.uitkomst.collectAsStateWithLifecycle()
    val focus = remember { FocusRequester() }
    // Toetsenbord alleen meteen openen als er nog niets gezocht is (niet bij terugkomen uit de viewer)
    LaunchedEffect(Unit) { if (term.isEmpty()) focus.requestFocus() }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.zoeken_in_documenten)) },
                actions = { InstellingenKnop(onInstellingen) }
            )
        }
    ) { innerPadding ->
        Column(Modifier.padding(innerPadding).fillMaxSize()) {
            OutlinedTextField(
                value = term,
                onValueChange = viewModel::zoek,
                singleLine = true,
                placeholder = { Text(stringResource(R.string.zoeken_in_tekst_hint)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_zoeken), contentDescription = null) },
                trailingIcon = {
                    if (term.isNotEmpty()) IconButton(onClick = { viewModel.zoek("") }) {
                        Icon(painterResource(R.drawable.ic_sluiten), contentDescription = stringResource(R.string.zoekterm_wissen))
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).focusRequester(focus)
            )
            val u = uitkomst
            when {
                u == null -> LegeTekst(stringResource(R.string.zoeken_uitleg))
                u.aantal == 0 -> LegeTekst(stringResource(R.string.niets_gevonden_tekst, u.term))
                else -> LazyColumn(contentPadding = PaddingValues(bottom = RuimteVoorPil + 8.dp)) {
                    item {
                        Text(
                            if (u.aantal >= ZoekRepository.MAX_TREFFERS) stringResource(R.string.meer_dan_treffers, ZoekRepository.MAX_TREFFERS)
                            else pluralStringResource(R.plurals.aantal_treffers, u.aantal, u.aantal),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                    u.groepen.forEach { (titel, treffers) ->
                        item(key = "kop-$titel") {
                            Text(
                                titel,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp)
                            )
                        }
                        items(treffers, key = { "${it.documentId}-${it.paginaNr}" }) { t ->
                            Column(
                                Modifier.fillMaxWidth()
                                    .clickable { onOpen(t.documentId, t.paginaNr, u.term) }
                                    .padding(horizontal = 16.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    stringResource(R.string.pagina_nummer, t.paginaNr + 1),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(fragmentMetMarkering(t.fragment, MaterialTheme.colorScheme.tertiary), style = MaterialTheme.typography.bodyMedium)
                            }
                            HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        }
                    }
                }
            }
        }
    }
}

/** Zet de markeringen uit de zoekindex om naar vette, gekleurde tekst. Regeleinden en reeksen spaties worden één spatie. */
fun fragmentMetMarkering(fragment: String, kleur: Color): AnnotatedString = buildAnnotatedString {
    var rest = fragment.replace(witruimte, " ")
    while (rest.isNotEmpty()) {
        val b = rest.indexOf(Zoektreffer.BEGIN)
        if (b < 0) { append(rest); break }
        append(rest.substring(0, b))
        val e = rest.indexOf(Zoektreffer.EIND, b + 1).let { if (it < 0) rest.length else it }
        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = kleur)) { append(rest.substring(b + 1, e)) }
        rest = if (e + 1 <= rest.length) rest.substring((e + 1).coerceAtMost(rest.length)) else ""
    }
}

private val witruimte = Regex("\\s+")
