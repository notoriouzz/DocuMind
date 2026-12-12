package nl.documind.app.ui.documenten

import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import nl.documind.app.R
import androidx.compose.ui.res.pluralStringResource
import nl.documind.app.ui.metAfbreken
import nl.documind.app.ui.groteLetters
import nl.documind.app.data.DocumentWeergave
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val DATUM: DateTimeFormatter = DateTimeFormatter.ofPattern("dd-MM-yyyy")

// Kolombreedtes; "Naam" krijgt de overige ruimte
private val BREEDTE_PAGINAS = 50.dp
private val BREEDTE_GROOTTE = 58.dp
private val BREEDTE_DATUM = 76.dp

/**
 * Compacte lijst met kolommen: Naam · Pagina's · Grootte · Toegevoegd op.
 * Tikken opent het document; lang drukken start het selecteren.
 */
@Composable
fun DocumentTabel(
    lijst: List<DocumentWeergave>,
    stand: LazyListState,
    selecteerModus: Boolean,
    geselecteerd: Set<Long>,
    onOpen: (Long) -> Unit,
    onLangDrukken: (Long) -> Unit,
    onWisselSelectie: (Long) -> Unit,
    onOpnieuwLezen: (Long) -> Unit,
) {
    val context = LocalContext.current
    val groot = groteLetters() // dan passen de kolommen niet: de gegevens onder de naam
    LazyColumn(state = stand, contentPadding = PaddingValues(bottom = nl.documind.app.ui.RuimteVoorPil + 8.dp)) {
        stickyHeader {
            Row(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer).padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (selecteerModus) Spacer(Modifier.width(32.dp))
                Kop(stringResource(R.string.kolom_naam), null, TextAlign.Start)
                if (!groot) {
                    Kop(stringResource(R.string.kolom_paginas), BREEDTE_PAGINAS, TextAlign.End)
                    Kop(stringResource(R.string.kolom_grootte), BREEDTE_GROOTTE, TextAlign.End)
                    Kop(stringResource(R.string.kolom_toegevoegd), BREEDTE_DATUM, TextAlign.End)
                }
            }
            HorizontalDivider()
        }
        items(lijst, key = { it.document.id }) { w ->
            val d = w.document
            val gekozen = d.id in geselecteerd
            val grootte = Formatter.formatShortFileSize(context, d.grootteBytes)
            val datum = DATUM.format(Instant.ofEpochMilli(d.toegevoegdOp).atZone(ZoneId.systemDefault()))
            Row(
                Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                        onClick = { if (selecteerModus) onWisselSelectie(d.id) else onOpen(d.id) },
                        onLongClick = { onLangDrukken(d.id) },
                    )
                    .then(if (gekozen) Modifier.background(selectieGroen().copy(alpha = 0.12f)) else Modifier)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (selecteerModus) {
                    SelectieBolletje(gekozen)
                    Spacer(Modifier.width(8.dp))
                }
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (d.favoriet) {
                            Icon(
                                painterResource(R.drawable.ic_ster), contentDescription = stringResource(R.string.favoriet),
                                tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.padding(end = 4.dp).width(16.dp)
                            )
                        }
                        Text(d.titel, style = MaterialTheme.typography.bodyMedium.metAfbreken(), maxLines = if (groot) 3 else 2, overflow = TextOverflow.Ellipsis)
                    }
                    if (groot) Text(
                        pluralStringResource(R.plurals.aantal_paginas, d.aantalPaginas, d.aantalPaginas) + " · $grootte · $datum",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    VerwerkRegel(d, onOpnieuw = { onOpnieuwLezen(d.id) })
                }
                if (!groot) {
                    Cel(d.aantalPaginas.toString(), BREEDTE_PAGINAS)
                    Cel(grootte, BREEDTE_GROOTTE)
                    Cel(datum, BREEDTE_DATUM)
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        }
    }
}

@Composable
private fun RowScope.Kop(tekst: String, breedte: Dp?, uitlijning: TextAlign) {
    Text(
        tekst,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = uitlijning,
        maxLines = 2,
        modifier = if (breedte == null) Modifier.weight(1f) else Modifier.width(breedte)
    )
}

@Composable
private fun Cel(tekst: String, breedte: Dp) {
    Text(
        tekst,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.End,
        maxLines = 1,
        modifier = Modifier.width(breedte)
    )
}
