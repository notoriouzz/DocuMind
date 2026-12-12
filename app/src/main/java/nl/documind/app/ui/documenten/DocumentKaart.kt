package nl.documind.app.ui.documenten

import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import nl.documind.app.ui.Delen

import android.graphics.Bitmap
import android.text.format.Formatter
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CardDefaults
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import nl.documind.app.ui.theme.SelectieGroenDonker
import nl.documind.app.ui.theme.SelectieGroenLicht
import androidx.compose.ui.semantics.semantics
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.documind.app.R
import nl.documind.app.ui.metAfbreken
import nl.documind.app.data.DocumentWeergave
import nl.documind.app.data.db.DocumentEntity
import nl.documind.app.data.db.MapEntity
import nl.documind.app.data.db.VerwerkStatus
import nl.documind.app.work.TekstLeesWorker
import androidx.compose.material3.LinearProgressIndicator
import nl.documind.app.data.db.TagEntity
import java.text.DateFormat
import java.util.Date

private enum class Dialoog { HERNOEMEN, VERWIJDEREN, MAP, TAGS }

/**
 * Eén document in een lijst, met menu (⋮) voor alle acties.
 * Gebruikt door het Documentenscherm.
 */
@Composable
fun DocumentKaart(
    weergave: DocumentWeergave,
    mappen: List<MapEntity>,
    alleTags: List<TagEntity>,
    acties: DocumentLijstViewModel,
    onOpen: () -> Unit,
    selecteerModus: Boolean = false,
    geselecteerd: Boolean = false,
    /** Lang drukken: selecteren starten. null = selecteren kan hier niet. */
    onLangDrukken: (() -> Unit)? = null,
    onWisselSelectie: () -> Unit = {},
) {
    val document = weergave.document
    val context = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    var dialoog by rememberSaveable { mutableStateOf<Dialoog?>(null) }
    val scope = rememberCoroutineScope()

    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardDefaults.elevatedShape)
            .combinedClickable(
                onClick = { if (selecteerModus) onWisselSelectie() else onOpen() },
                onLongClick = onLangDrukken,
            )
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (selecteerModus) {
                SelectieBolletje(geselecteerd)
                Spacer(Modifier.width(12.dp))
            }
            Miniatuur(document.hash) { acties.miniatuur(document) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Top) {
                    if (document.favoriet) {
                        Icon(
                            painterResource(R.drawable.ic_ster), contentDescription = stringResource(R.string.favoriet),
                            tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.padding(top = 4.dp, end = 4.dp).size(18.dp)
                        )
                    }
                    Text(document.titel, style = MaterialTheme.typography.titleMedium.metAfbreken(), maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
                Text(
                    pluralStringResource(R.plurals.aantal_paginas, document.aantalPaginas, document.aantalPaginas) +
                        " · " + Formatter.formatShortFileSize(context, document.grootteBytes) +
                        " · " + DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(document.toegevoegdOp)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val extra = listOfNotNull(weergave.mapNaam?.let { "▸ $it" }) + weergave.tags.map { "#${it.naam}" }
                if (extra.isNotEmpty()) {
                    Text(
                        extra.joinToString("  "),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.tertiary,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                VerwerkRegel(document, onOpnieuw = { acties.opnieuwLezen(document.id); TekstLeesWorker.start(context) })
            }
            if (!selecteerModus) Box {
                IconButton(onClick = { menu = true }) {
                    Icon(painterResource(R.drawable.ic_meer), contentDescription = stringResource(R.string.meer_opties, document.titel))
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(if (document.favoriet) R.string.favoriet_uit else R.string.favoriet_aan)) },
                        leadingIcon = { Icon(painterResource(if (document.favoriet) R.drawable.ic_ster else R.drawable.ic_ster_rand), null) },
                        onClick = { menu = false; acties.zetFavoriet(document.id, !document.favoriet) }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.naar_map)) },
                        leadingIcon = { Icon(painterResource(R.drawable.ic_map), null) },
                        onClick = { menu = false; dialoog = Dialoog.MAP }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.tags)) },
                        leadingIcon = { Icon(painterResource(R.drawable.ic_tag), null) },
                        onClick = { menu = false; dialoog = Dialoog.TAGS }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.hernoemen)) },
                        leadingIcon = { Icon(painterResource(R.drawable.ic_bewerken), null) },
                        onClick = { menu = false; dialoog = Dialoog.HERNOEMEN }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.delen)) },
                        leadingIcon = { Icon(painterResource(R.drawable.ic_delen), null) },
                        onClick = { menu = false; scope.launch { Delen.pdfs(context, listOf(acties.bestandVan(document) to document.titel)) } }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.verwijderen), color = MaterialTheme.colorScheme.error) },
                        leadingIcon = { Icon(painterResource(R.drawable.ic_prullenbak), null, tint = MaterialTheme.colorScheme.error) },
                        onClick = { menu = false; dialoog = Dialoog.VERWIJDEREN }
                    )
                }
            }
        }
    }

    val sluit = { dialoog = null }
    when (dialoog) {
        Dialoog.HERNOEMEN -> NaamDialoog(
            titel = stringResource(R.string.hernoemen), label = stringResource(R.string.titel), begin = document.titel,
            onBevestig = { acties.hernoem(document.id, it); sluit() }, onAnnuleer = sluit
        )
        Dialoog.VERWIJDEREN -> BevestigDialoog(
            titel = stringResource(R.string.verwijderen_titel),
            tekst = stringResource(R.string.verwijderen_uitleg, document.titel),
            knop = stringResource(R.string.verwijderen),
            onBevestig = { acties.verwijder(document); sluit() }, onAnnuleer = sluit
        )
        Dialoog.MAP -> MapKiezerDialoog(
            mappen = mappen, huidig = document.mapId,
            onKies = { acties.verplaatsNaarMap(document.id, it); sluit() },
            onNieuweMap = { acties.verplaatsNaarNieuweMap(document.id, it); sluit() },
            onAnnuleer = sluit
        )
        Dialoog.TAGS -> TagsDialoog(
            alleTags = alleTags, documentTags = weergave.tags,
            onAan = { acties.voegTagToe(document.id, it) },
            onUit = { acties.verwijderTagVan(document.id, it) },
            onKlaar = sluit
        )
        null -> Unit
    }
}

/** Stand van het tekst lezen; niets als het klaar is. */
@Composable
fun VerwerkRegel(document: DocumentEntity, onOpnieuw: () -> Unit) {
    when (document.verwerkStatus) {
        VerwerkStatus.KLAAR.name -> Unit
        VerwerkStatus.FOUT.name -> Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.verwerking_fout), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
            TextButton(onClick = onOpnieuw) { Text(stringResource(R.string.opnieuw_proberen)) }
        }
        else -> Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            val bezig = document.verwerkStatus == VerwerkStatus.BEZIG.name
            Text(
                when (document.verwerkStatus) {
                    VerwerkStatus.BEZIG.name -> stringResource(R.string.verwerking_bezig, document.verwerktePaginas, document.aantalPaginas)
                    VerwerkStatus.OCR.name -> stringResource(R.string.verwerking_ocr)
                    VerwerkStatus.STRUCTUUR.name -> stringResource(R.string.verwerking_structuur)
                    else -> stringResource(R.string.verwerking_wacht)
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (bezig) {
                LinearProgressIndicator(
                    progress = { document.verwerktePaginas / document.aantalPaginas.coerceAtLeast(1).toFloat() },
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        }
    }
}

/** Rond selectiebolletje: leeg rondje, of groen met een vinkje als het document geselecteerd is. */
@Composable
fun SelectieBolletje(geselecteerd: Boolean) {
    val groen = selectieGroen()
    val beschrijving = stringResource(if (geselecteerd) R.string.geselecteerd else R.string.niet_geselecteerd)
    Box(
        Modifier
            .size(24.dp)
            .clip(CircleShape)
            .then(
                if (geselecteerd) Modifier.background(groen)
                else Modifier.border(2.dp, MaterialTheme.colorScheme.outline, CircleShape)
            )
            .semantics { contentDescription = beschrijving },
        contentAlignment = Alignment.Center
    ) {
        if (geselecteerd) {
            Icon(painterResource(R.drawable.ic_vinkje), contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
        }
    }
}

/** Vast groen (licht/donker), onafhankelijk van dynamische kleuren. */
@Composable
fun selectieGroen(): Color =
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) SelectieGroenDonker else SelectieGroenLicht

/** Miniatuur van pagina 1; grijs vlak zolang hij nog getekend wordt. */
@Composable
fun Miniatuur(sleutel: String, laad: suspend () -> Bitmap?) {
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

/** Dialoog om een naam in te vullen; de huidige tekst staat geselecteerd en het toetsenbord gaat direct open. */
@Composable
fun NaamDialoog(titel: String, label: String, begin: String, onBevestig: (String) -> Unit, onAnnuleer: () -> Unit) {
    var tekst by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(begin, selection = TextRange(0, begin.length)))
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onAnnuleer,
        title = { Text(titel) },
        text = {
            OutlinedTextField(
                value = tekst, onValueChange = { tekst = it }, singleLine = true,
                label = { Text(label) }, modifier = Modifier.focusRequester(focus)
            )
        },
        confirmButton = { TextButton(onClick = { onBevestig(tekst.text) }, enabled = tekst.text.isNotBlank()) { Text(stringResource(R.string.opslaan)) } },
        dismissButton = { TextButton(onClick = onAnnuleer) { Text(stringResource(R.string.annuleren)) } }
    )
}

@Composable
fun BevestigDialoog(titel: String, tekst: String, knop: String, onBevestig: () -> Unit, onAnnuleer: () -> Unit) {
    AlertDialog(
        onDismissRequest = onAnnuleer,
        title = { Text(titel) },
        text = { Text(tekst) },
        confirmButton = { TextButton(onClick = onBevestig) { Text(knop, color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = onAnnuleer) { Text(stringResource(R.string.annuleren)) } }
    )
}

@Composable
private fun MapKiezerDialoog(
    mappen: List<MapEntity>, huidig: Long?,
    onKies: (Long?) -> Unit, onNieuweMap: (String) -> Unit, onAnnuleer: () -> Unit,
) {
    var nieuw by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onAnnuleer,
        title = { Text(stringResource(R.string.naar_map)) },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                KeuzeRegel(stringResource(R.string.geen_map), gekozen = huidig == null) { onKies(null) }
                mappen.forEach { m -> KeuzeRegel(m.naam, gekozen = m.id == huidig) { onKies(m.id) } }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                OutlinedTextField(
                    value = nieuw, onValueChange = { nieuw = it }, singleLine = true,
                    label = { Text(stringResource(R.string.nieuwe_map)) }, modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onNieuweMap(nieuw) }, enabled = nieuw.isNotBlank()) { Text(stringResource(R.string.maken_en_verplaatsen)) }
        },
        dismissButton = { TextButton(onClick = onAnnuleer) { Text(stringResource(R.string.annuleren)) } }
    )
}

@Composable
private fun KeuzeRegel(tekst: String, gekozen: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = gekozen, onClick = null)
        Spacer(Modifier.width(8.dp))
        Text(tekst, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun TagsDialoog(
    alleTags: List<TagEntity>, documentTags: List<TagEntity>,
    onAan: (String) -> Unit, onUit: (Long) -> Unit, onKlaar: () -> Unit,
) {
    var nieuw by rememberSaveable { mutableStateOf("") }
    val actief = documentTags.map { it.id }.toSet()
    AlertDialog(
        onDismissRequest = onKlaar,
        title = { Text(stringResource(R.string.tags)) },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (alleTags.isEmpty()) {
                    Text(stringResource(R.string.nog_geen_tags), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                alleTags.forEach { tag ->
                    val aan = tag.id in actief
                    Row(
                        Modifier.fillMaxWidth().clickable { if (aan) onUit(tag.id) else onAan(tag.naam) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = aan, onCheckedChange = null)
                        Spacer(Modifier.width(8.dp))
                        Text("#${tag.naam}", style = MaterialTheme.typography.bodyLarge)
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = nieuw, onValueChange = { nieuw = it }, singleLine = true,
                        label = { Text(stringResource(R.string.nieuwe_tag)) }, modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { onAan(nieuw); nieuw = "" }, enabled = nieuw.isNotBlank()) {
                        Icon(painterResource(R.drawable.ic_toevoegen), contentDescription = stringResource(R.string.tag_toevoegen))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onKlaar) { Text(stringResource(R.string.klaar)) } }
    )
}
