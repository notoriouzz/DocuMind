package nl.documind.app.ui.viewer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.res.pluralStringResource
import nl.documind.app.R
import nl.documind.app.data.Markeerkleur
import nl.documind.app.data.db.MarkeerwoordEntity
import nl.documind.app.data.db.NotitieEntity

/** Welke notitie bewerkt wordt: [id] null = nieuwe notitie op [pagina]. */
data class NotitieBewerking(val pagina: Int, val id: Long?, val tekst: String)

/** Notitie maken of bewerken. Leegmaken en opslaan = verwijderen. */
@Composable
fun NotitieDialoog(pagina: Int, begin: String, bestaand: Boolean, onOpslaan: (String) -> Unit, onVerwijder: () -> Unit, onAnnuleer: () -> Unit) {
    var tekst by rememberSaveable { mutableStateOf(begin) }
    AlertDialog(
        onDismissRequest = onAnnuleer,
        title = { Text(stringResource(R.string.notitie_pagina, pagina + 1)) },
        text = {
            OutlinedTextField(
                value = tekst, onValueChange = { tekst = it },
                minLines = 4, maxLines = 10,
                placeholder = { Text(stringResource(R.string.notitie_hint)) },
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = { TextButton(onClick = { onOpslaan(tekst) }) { Text(stringResource(R.string.opslaan)) } },
        dismissButton = {
            Row {
                if (bestaand) TextButton(onClick = onVerwijder) { Text(stringResource(R.string.verwijderen), color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onAnnuleer) { Text(stringResource(R.string.annuleren)) }
            }
        }
    )
}

/** Overzicht van bladwijzers en notities; tik om naar de pagina te gaan. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotitiesPaneel(
    bladwijzers: Set<Int>,
    notities: List<NotitieEntity>,
    onGa: (Int) -> Unit,
    onBewerk: (NotitieEntity) -> Unit,
    onBladwijzerWeg: (Int) -> Unit,
    onSluit: () -> Unit,
    onDelen: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onSluit) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.bladwijzers_en_notities),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f)
            )
            if (bladwijzers.isNotEmpty() || notities.isNotEmpty()) {
                IconButton(onClick = onDelen) {
                    Icon(painterResource(R.drawable.ic_delen), contentDescription = stringResource(R.string.notities_delen))
                }
            }
        }
        if (bladwijzers.isEmpty() && notities.isEmpty()) {
            Text(
                stringResource(R.string.nog_geen_notities),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp)
            )
        }
        // Alles op paginavolgorde: bladwijzers en notities door elkaar
        val regels = (bladwijzers.map { it to null } + notities.map { it.paginaNr to it }).sortedBy { it.first }
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 520.dp)) {
            items(regels) { (pagina, notitie) ->
                Row(
                    Modifier.fillMaxWidth().clickable { onGa(pagina) }.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painterResource(if (notitie == null) R.drawable.ic_bladwijzer else R.drawable.ic_notitie),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.pagina_nummer, pagina + 1), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(notitie?.tekst ?: stringResource(R.string.bladwijzer), style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    }
                    if (notitie != null) {
                        IconButton(onClick = { onBewerk(notitie) }) {
                            Icon(painterResource(R.drawable.ic_bewerken), contentDescription = stringResource(R.string.notitie_bewerken))
                        }
                    } else {
                        IconButton(onClick = { onBladwijzerWeg(pagina) }) {
                            Icon(painterResource(R.drawable.ic_sluiten), contentDescription = stringResource(R.string.bladwijzer_weg))
                        }
                    }
                }
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            }
        }
        Spacer(Modifier.size(24.dp))
    }
}

/** Eigen woordenlijst: elk woord krijgt overal in het document een kleur. */
@Composable
fun MarkeerDialoog(
    woorden: List<MarkeerwoordEntity>,
    onVoegToe: (String, Markeerkleur) -> Unit,
    onVerwijder: (Long) -> Unit,
    /** null = er is geen AI-model. */
    ai: AiKleuren?,
    onAi: () -> Unit,
    onAiWissen: () -> Unit,
    onSluit: () -> Unit,
) {
    var nieuw by rememberSaveable { mutableStateOf("") }
    var kleur by rememberSaveable { mutableStateOf(Markeerkleur.GEEL) }
    AlertDialog(
        onDismissRequest = onSluit,
        title = { Text(stringResource(R.string.woorden_markeren)) },
        text = {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.woorden_markeren_uitleg), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (ai != null) AiWoorden(ai, woorden.any { it.doorAi }, onAi, onAiWissen)
                woorden.forEach { w ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(18.dp).background(Color(w.kleur or 0xFF000000L), CircleShape))
                        Spacer(Modifier.width(10.dp))
                        Text(w.woord, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        IconButton(onClick = { onVerwijder(w.id) }) {
                            Icon(painterResource(R.drawable.ic_prullenbak), contentDescription = stringResource(R.string.verwijderen_van, w.woord), tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                HorizontalDivider()
                OutlinedTextField(
                    value = nieuw, onValueChange = { nieuw = it }, singleLine = true,
                    label = { Text(stringResource(R.string.nieuw_woord)) }, modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Markeerkleur.entries.forEach { k ->
                        val gekozen = k == kleur
                        Box(
                            Modifier.size(32.dp)
                                .background(Color(k.argb or 0xFF000000L), CircleShape)
                                .then(if (gekozen) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                                .clickable { kleur = k }
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { onVoegToe(nieuw, kleur); nieuw = "" }, enabled = nieuw.trim().length >= 2) {
                        Text(stringResource(R.string.toevoegen))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onSluit) { Text(stringResource(R.string.klaar)) } }
    )
}

/** De AI woorden laten kiezen uit de pagina's die je leest, met wat de kleuren betekenen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiWoorden(ai: AiKleuren, heeftAiWoorden: Boolean, onKies: () -> Unit, onWissen: () -> Unit) {
    val uitleg = when (ai) {
        AiKleuren.Rust -> stringResource(R.string.ai_woorden_uitleg)
        AiKleuren.Bezig -> stringResource(R.string.ai_woorden_bezig)
        AiKleuren.GeenTekst -> stringResource(R.string.geen_tekst_op_pagina)
        is AiKleuren.Klaar -> pluralStringResource(R.plurals.ai_woorden_klaar, ai.uitslag.aantal, ai.uitslag.aantal, ai.uitslag.van + 1, ai.uitslag.tot + 1)
        is AiKleuren.Fout -> stringResource(R.string.ai_woorden_fout, ai.reden)
    }
    Text(uitleg, style = MaterialTheme.typography.bodySmall, color = if (ai is AiKleuren.Fout) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(onClick = onKies, enabled = ai != AiKleuren.Bezig) {
            if (ai == AiKleuren.Bezig) {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
            }
            Text(stringResource(R.string.ai_woorden_kiezen))
        }
        if (heeftAiWoorden && ai != AiKleuren.Bezig) TextButton(onClick = onWissen) { Text(stringResource(R.string.ai_woorden_wissen)) }
    }
}
