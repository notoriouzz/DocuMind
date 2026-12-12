package nl.documind.app.ui.viewer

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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.documind.app.R
import nl.documind.app.data.Instellingen
import nl.documind.app.data.InstellingenRepository
import nl.documind.app.data.LeesKleur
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
    onSamenvatting: () -> Unit,
    onFlashcards: () -> Unit,
    /** null = geen koppen herkend, dus geen mindmap. */
    onMindmap: (() -> Unit)?,
) {
    DropdownMenu(expanded = open, onDismissRequest = onSluit) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.vraag_over_document)) },
            leadingIcon = { androidx.compose.material3.Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_onderdeel_chat), null) },
            onClick = onVraagAi
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.samenvattingen)) },
            leadingIcon = { androidx.compose.material3.Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_onderdeel_samenvatting), null) },
            onClick = onSamenvatting
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.flashcards)) },
            leadingIcon = { androidx.compose.material3.Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_onderdeel_flashcards), null) },
            onClick = onFlashcards
        )
        if (onMindmap != null) DropdownMenuItem(
            text = { Text(stringResource(R.string.mindmap)) },
            leadingIcon = { androidx.compose.material3.Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_onderdeel_mindmap), null) },
            onClick = onMindmap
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
) {
    val (papier, inkt) = Leesmodus.kleuren(LocalLeesKleur.current)
    LazyColumn(
        state = lijst,
        modifier = Modifier.fillMaxSize().background(papier),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    ) {
        items(aantal, key = { it }) { nr ->
            val tekst by produceState<String?>(null, nr) { value = laad(nr) }
            Column(Modifier.fillMaxWidth().padding(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    stringResource(R.string.pagina_nummer, nr + 1),
                    style = MaterialTheme.typography.labelMedium,
                    color = inkt.copy(alpha = 0.55f)
                )
                val t = tekst
                when {
                    t == null -> Unit
                    t.isBlank() -> Text(stringResource(R.string.geen_tekst_op_pagina), color = inkt.copy(alpha = 0.55f), fontSize = (grootte - 2).sp)
                    else -> Leesmodus.alineas(t).forEach { alinea ->
                        val kop = KopHerkenner.herken(alinea) != null
                        val zichtbaar = if (kop) KopHerkenner.netjes(alinea) else alinea
                        // Zin die nu voorgelezen wordt: lichtblauwe achtergrond
                        val bereik = if (nr == voorleesPagina && voorleesZin.isNotBlank()) zinBereik(alinea, voorleesZin) else null
                        // Gemarkeerde alinea vanzelf in beeld schuiven (een pagina kan langer zijn dan het scherm)
                        val inBeeld = remember { BringIntoViewRequester() }
                        if (bereik != null) LaunchedEffect(voorleesZin) { inBeeld.bringIntoView() }
                        Text(
                            modifier = Modifier.bringIntoViewRequester(inBeeld),
                            text = if (bereik == null || kop) AnnotatedString(zichtbaar) else buildAnnotatedString {
                                append(zichtbaar)
                                addStyle(SpanStyle(background = Color(VOORLEES_KLEUR)), bereik.first, bereik.last + 1)
                            },
                            color = inkt,
                            fontSize = if (kop) (grootte + 2).sp else grootte.sp,
                            lineHeight = (grootte * 1.5f).sp,
                            fontWeight = if (kop) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
                HorizontalDivider(color = inkt.copy(alpha = 0.12f))
            }
        }
    }
}
