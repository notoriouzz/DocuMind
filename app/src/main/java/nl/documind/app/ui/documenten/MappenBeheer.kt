package nl.documind.app.ui.documenten

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import nl.documind.app.R
import nl.documind.app.data.db.MapEntity
import nl.documind.app.data.db.TagEntity

@Composable
internal fun FilterKnop(tekst: String, gekozen: Boolean, icoon: Int? = null, onClick: () -> Unit) {
    FilterChip(
        selected = gekozen,
        onClick = onClick,
        label = { Text(tekst) },
        leadingIcon = icoon?.let { { Icon(painterResource(it), contentDescription = null, modifier = Modifier.size(18.dp)) } }
    )
}

private sealed interface BeheerActie {
    data object NieuweMap : BeheerActie
    data class HernoemMap(val map: MapEntity) : BeheerActie
    data class VerwijderMap(val map: MapEntity) : BeheerActie
    data class VerwijderTag(val tag: TagEntity) : BeheerActie
}

/** Mappen maken/hernoemen/verwijderen en tags verwijderen. Documenten blijven altijd bestaan. */
@Composable
internal fun BeheerDialoog(
    mappen: List<MapEntity>, tags: List<TagEntity>, fout: String?,
    onNieuweMap: (String) -> Unit, onHernoemMap: (Long, String) -> Unit,
    onVerwijderMap: (Long) -> Unit, onVerwijderTag: (Long) -> Unit,
    onKlaar: () -> Unit,
) {
    var actie by remember { mutableStateOf<BeheerActie?>(null) }
    AlertDialog(
        onDismissRequest = onKlaar,
        title = { Text(stringResource(R.string.mappen_en_tags_beheren)) },
        text = {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                if (fout != null) {
                    Text(fout, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 8.dp))
                }
                Text(stringResource(R.string.mappen), style = MaterialTheme.typography.titleSmall)
                if (mappen.isEmpty()) Text(stringResource(R.string.nog_geen_mappen), color = MaterialTheme.colorScheme.onSurfaceVariant)
                mappen.forEach { m ->
                    BeheerRegel(m.naam, onHernoem = { actie = BeheerActie.HernoemMap(m) }, onVerwijder = { actie = BeheerActie.VerwijderMap(m) })
                }
                TextButton(onClick = { actie = BeheerActie.NieuweMap }) { Text(stringResource(R.string.nieuwe_map)) }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Text(stringResource(R.string.tags), style = MaterialTheme.typography.titleSmall)
                if (tags.isEmpty()) Text(stringResource(R.string.nog_geen_tags), color = MaterialTheme.colorScheme.onSurfaceVariant)
                tags.forEach { t -> BeheerRegel("#${t.naam}", onHernoem = null, onVerwijder = { actie = BeheerActie.VerwijderTag(t) }) }
            }
        },
        confirmButton = { TextButton(onClick = onKlaar) { Text(stringResource(R.string.klaar)) } }
    )

    val sluit = { actie = null }
    when (val a = actie) {
        BeheerActie.NieuweMap -> NaamDialoog(
            stringResource(R.string.nieuwe_map), stringResource(R.string.naam), "",
            onBevestig = { onNieuweMap(it); sluit() }, onAnnuleer = sluit
        )
        is BeheerActie.HernoemMap -> NaamDialoog(
            stringResource(R.string.map_hernoemen), stringResource(R.string.naam), a.map.naam,
            onBevestig = { onHernoemMap(a.map.id, it); sluit() }, onAnnuleer = sluit
        )
        is BeheerActie.VerwijderMap -> BevestigDialoog(
            stringResource(R.string.map_verwijderen_titel), stringResource(R.string.map_verwijderen_uitleg, a.map.naam),
            stringResource(R.string.verwijderen), onBevestig = { onVerwijderMap(a.map.id); sluit() }, onAnnuleer = sluit
        )
        is BeheerActie.VerwijderTag -> BevestigDialoog(
            stringResource(R.string.tag_verwijderen_titel), stringResource(R.string.tag_verwijderen_uitleg, a.tag.naam),
            stringResource(R.string.verwijderen), onBevestig = { onVerwijderTag(a.tag.id); sluit() }, onAnnuleer = sluit
        )
        null -> Unit
    }
}

@Composable
private fun BeheerRegel(tekst: String, onHernoem: (() -> Unit)?, onVerwijder: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(tekst, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        if (onHernoem != null) {
            IconButton(onClick = onHernoem) {
                Icon(painterResource(R.drawable.ic_bewerken), contentDescription = stringResource(R.string.hernoemen_van, tekst))
            }
        } else {
            Spacer(Modifier.width(48.dp))
        }
        IconButton(onClick = onVerwijder) {
            Icon(painterResource(R.drawable.ic_prullenbak), contentDescription = stringResource(R.string.verwijderen_van, tekst), tint = MaterialTheme.colorScheme.error)
        }
    }
}
