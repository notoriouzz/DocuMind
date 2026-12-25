package nl.documind.app.ui.viewer

import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import nl.documind.app.pdf.woorden
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.documind.app.R
import nl.documind.app.data.Instellingen
import nl.documind.app.data.InstellingenRepository
import nl.documind.app.data.LeesKleur
import nl.documind.app.data.Markeerkleur
import nl.documind.app.data.db.MarkeerwoordEntity
import nl.documind.app.rag.KopHerkenner

/** Huidige paginakleur, voor alle onderdelen van de viewer. */
val LocalLeesKleur = staticCompositionLocalOf { LeesKleur.NORMAAL }

/** Menu (⋮) in de viewer: paginakleur, tekstweergave en lettergrootte. */
@Composable
fun LeesMenu(
    open: Boolean,
    lees: Instellingen,
    onKleur: (LeesKleur) -> Unit,
    onTekstWeergave: (Boolean) -> Unit,
    onGrootte: (Int) -> Unit,
    onSluit: () -> Unit,
    bladwijzerAan: Boolean,
    onBladwijzer: () -> Unit,
    onNotitie: () -> Unit,
    onOverzicht: () -> Unit,
    onMarkeren: () -> Unit,
    onDelen: () -> Unit,
    onVraagAi: () -> Unit,
    onVraagPagina: () -> Unit,
    onSamenvatting: () -> Unit,
    onFlashcards: () -> Unit,
) {
    DropdownMenu(expanded = open, onDismissRequest = onSluit) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.vraag_over_document)) },
            leadingIcon = { androidx.compose.material3.Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_onderdeel_chat), null) },
            onClick = onVraagAi
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.vraag_over_pagina)) },
            leadingIcon = { androidx.compose.material3.Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_onderdeel_documenten), null) },
            onClick = onVraagPagina
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.samenvatting_maken)) },
            leadingIcon = { androidx.compose.material3.Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_onderdeel_samenvatting), null) },
            onClick = onSamenvatting
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.oefenen)) },
            leadingIcon = { androidx.compose.material3.Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_onderdeel_flashcards), null) },
            onClick = onFlashcards
        )
        HorizontalDivider()
        DropdownMenuItem(
            text = { Text(stringResource(if (bladwijzerAan) R.string.bladwijzer_weg else R.string.bladwijzer_zetten)) },
            leadingIcon = { androidx.compose.material3.Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_bladwijzer), null) },
            onClick = onBladwijzer
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.notitie_toevoegen)) },
            leadingIcon = { androidx.compose.material3.Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_notitie), null) },
            onClick = onNotitie
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.bladwijzers_en_notities)) },
            leadingIcon = { androidx.compose.material3.Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_inhoud), null) },
            onClick = onOverzicht
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.woorden_markeren)) },
            leadingIcon = { androidx.compose.material3.Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_markeren), null) },
            onClick = onMarkeren
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.pdf_delen)) },
            leadingIcon = { androidx.compose.material3.Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_delen), null) },
            onClick = onDelen
        )
        HorizontalDivider()
        Text(
            stringResource(R.string.paginakleur),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
        listOf(
            LeesKleur.NORMAAL to R.string.kleur_normaal,
            LeesKleur.BEIGE to R.string.kleur_beige,
            LeesKleur.NACHT to R.string.kleur_nacht,
        ).forEach { (kleur, tekst) ->
            DropdownMenuItem(
                text = { Text(stringResource(tekst)) },
                leadingIcon = { RadioButton(selected = lees.leesKleur == kleur, onClick = null) },
                onClick = { onKleur(kleur) }
            )
        }
        HorizontalDivider()
        DropdownMenuItem(
            text = { Text(stringResource(R.string.alleen_tekst)) },
            trailingIcon = { Switch(checked = lees.tekstWeergave, onCheckedChange = null) },
            onClick = { onTekstWeergave(!lees.tekstWeergave) }
        )
        if (lees.tekstWeergave) {
            Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { onGrootte(-2) }, enabled = lees.tekstGrootte > InstellingenRepository.MIN_TEKST) { Text("A−", fontSize = 14.sp) }
                Text(stringResource(R.string.lettergrootte, lees.tekstGrootte), style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = { onGrootte(2) }, enabled = lees.tekstGrootte < InstellingenRepository.MAX_TEKST) { Text("A+", fontSize = 20.sp) }
            }
        }
    }
}

/**
 * Alleen de tekst van het document, pagina na pagina, in lopende alinea's.
 * Eén item per pagina, zodat paginanummers, inhoudsopgave, zoeken en voorlezen gewoon blijven werken.
 */
@Composable
fun TekstWeergave(
    aantal: Int,
    lijst: LazyListState,
    grootte: Int,
    laad: suspend (Int) -> String?,
    voorleesPagina: Int = -1,
    voorleesZin: String = "",
    voorleesWoord: Int = -1,
    markeerwoorden: List<MarkeerwoordEntity> = emptyList(),
    /** Waar nu op gezocht wordt: geel, net als op de PDF-pagina. */
    zoekwoorden: List<String> = emptyList(),
    /** Getikt op het hoeveelste woord van een pagina; null = tikken doet niets. */
    onTik: ((pagina: Int, woord: Int) -> Unit)? = null,
) {
    val tik by rememberUpdatedState(onTik)
    val (papier, inkt) = Leesmodus.kleuren(LocalLeesKleur.current)
    LazyColumn(
        state = lijst,
        modifier = Modifier.fillMaxSize().background(papier),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    ) {
        items(aantal, key = { it }) { nr ->
            val tekst by produceState<String?>(null, nr) { value = laad(nr) }
            SelectionContainer { Column(Modifier.fillMaxWidth().padding(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    stringResource(R.string.pagina_nummer, nr + 1),
                    style = MaterialTheme.typography.labelMedium,
                    color = inkt.copy(alpha = 0.55f)
                )
                val alineas = remember(tekst) { tekst?.let(Leesmodus::alineas) }
                val voorlezen = if (nr == voorleesPagina && alineas != null) voorleesBereiken(alineas, voorleesZin, voorleesWoord) else emptyMap()
                when {
                    alineas == null -> Unit
                    alineas.isEmpty() -> Text(stringResource(R.string.geen_tekst_op_pagina), color = inkt.copy(alpha = 0.55f), fontSize = (grootte - 2).sp)
                    else -> alineas.forEachIndexed { i, alinea ->
                        val kop = KopHerkenner.herken(alinea) != null
                        val zichtbaar = if (kop) KopHerkenner.netjes(alinea) else alinea
                        // Woord dat nu voorgelezen wordt: oranje achtergrond (een kop helemaal, die ziet er hier anders uit)
                        val bereik = voorlezen[i]?.let { if (kop) zichtbaar.indices else it }
                        // Gemarkeerde alinea vanzelf in beeld schuiven (een pagina kan langer zijn dan het scherm)
                        val inBeeld = remember { BringIntoViewRequester() }
                        if (bereik != null) LaunchedEffect(voorleesZin) { inBeeld.bringIntoView() }
                        var opmaak by remember { mutableStateOf<TextLayoutResult?>(null) }
                        Text(
                            // Tijdens het voorlezen is tikken "lees hier verder"; anders kun je tekst selecteren
                            modifier = Modifier.bringIntoViewRequester(inBeeld).then(if (onTik == null) Modifier else Modifier.pointerInput(alineas) {
                                detectTapGestures { plek ->
                                    val teken = opmaak?.getOffsetForPosition(plek) ?: return@detectTapGestures
                                    tik?.invoke(nr, alineas.take(i).sumOf { it.woorden().size } + (alinea.take(teken + 1).woorden().size - 1).coerceAtLeast(0))
                                }
                            }),
                            onTextLayout = { opmaak = it },
                            text = buildAnnotatedString {
                                append(zichtbaar)
                                markeerwoorden.forEach { m ->
                                    Regex(Regex.escape(m.woord), RegexOption.IGNORE_CASE).findAll(zichtbaar).forEach {
                                        addStyle(SpanStyle(background = Color(m.kleur)), it.range.first, it.range.last + 1)
                                    }
                                }
                                // shortcut: "cafe" kleurt "café" hier niet, terwijl zoeken het wel vindt; oplossen als iemand erover valt
                                zoekwoorden.forEach { w ->
                                    Regex("(?<![\\p{L}\\p{N}])" + Regex.escape(w), RegexOption.IGNORE_CASE).findAll(zichtbaar).forEach {
                                        addStyle(SpanStyle(background = Color(Markeerkleur.GEEL.argb)), it.range.first, it.range.last + 1)
                                    }
                                }
                                bereik?.let { addStyle(SpanStyle(background = Color(VOORLEES_KLEUR)), it.first, it.last + 1) }
                            },
                            color = inkt,
                            fontSize = if (kop) (grootte + 2).sp else grootte.sp,
                            lineHeight = (grootte * 1.5f).sp,
                            fontWeight = if (kop) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
                HorizontalDivider(color = inkt.copy(alpha = 0.12f))
            } }
        }
    }
}
