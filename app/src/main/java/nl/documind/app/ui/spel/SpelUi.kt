package nl.documind.app.ui.spel

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import nl.documind.app.DocuMindApp
import nl.documind.app.R
import nl.documind.app.data.Instellingen
import nl.documind.app.data.InstellingenRepository
import nl.documind.app.study.Badge
import nl.documind.app.study.GamificatieRepository
import nl.documind.app.study.Palet
import nl.documind.app.study.Spel
import nl.documind.app.study.Spelstand
import nl.documind.app.ui.theme.paletVoorbeeld

// ---------- Teksten en plaatjes bij badges en paletten ----------

/** Pictogram (emoji), naam en uitleg van een badge. */
private data class BadgeInfo(val emoji: String, @param:StringRes val naam: Int, @param:StringRes val uitleg: Int)

private fun info(b: Badge): BadgeInfo = when (b) {
    Badge.EERSTE_PAGINA -> BadgeInfo("📄", R.string.badge_eerste_pagina, R.string.badge_eerste_pagina_uitleg)
    Badge.BOEKENWURM -> BadgeInfo("📚", R.string.badge_boekenwurm, R.string.badge_boekenwurm_uitleg)
    Badge.WETSKENNER -> BadgeInfo("⚖️", R.string.badge_wetskenner, R.string.badge_wetskenner_uitleg)
    Badge.EERSTE_NOTITIE -> BadgeInfo("✏️", R.string.badge_eerste_notitie, R.string.badge_eerste_notitie_uitleg)
    Badge.AANTEKENAAR -> BadgeInfo("📝", R.string.badge_aantekenaar, R.string.badge_aantekenaar_uitleg)
    Badge.LUISTERAAR -> BadgeInfo("🎧", R.string.badge_luisteraar, R.string.badge_luisteraar_uitleg)
    Badge.REEKS_3 -> BadgeInfo("🔥", R.string.badge_reeks_3, R.string.badge_reeks_3_uitleg)
    Badge.REEKS_7 -> BadgeInfo("🌟", R.string.badge_reeks_7, R.string.badge_reeks_7_uitleg)
    Badge.REEKS_30 -> BadgeInfo("🏆", R.string.badge_reeks_30, R.string.badge_reeks_30_uitleg)
    Badge.DOORZETTER -> BadgeInfo("💪", R.string.badge_doorzetter, R.string.badge_doorzetter_uitleg)
}

@StringRes
fun paletNaam(p: Palet): Int = when (p) {
    Palet.STANDAARD -> R.string.palet_standaard
    Palet.OCEAAN -> R.string.palet_oceaan
    Palet.BOS -> R.string.palet_bos
    Palet.ZONSONDERGANG -> R.string.palet_zonsondergang
    Palet.LAVENDEL -> R.string.palet_lavendel
    Palet.ROBIJN -> R.string.palet_robijn
    Palet.GOUD -> R.string.palet_goud
}

// ---------- XP-balk in de kop van het startscherm ----------

/** Level, XP-balk, reeks en badge-plekken. Tik → Prestaties. */
@Composable
fun XpKop(stand: Spelstand, onClick: () -> Unit) {
    ElevatedCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.level_x, stand.level), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(10.dp))
                Text(
                    stringResource(R.string.xp_voortgang, stand.xpInLevel, stand.xpLevelGrootte),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                if (stand.reeks > 0) {
                    Text("🔥 ${stand.reeks}", style = MaterialTheme.typography.titleSmall)
                }
            }
            LinearProgressIndicator(
                progress = { stand.xpInLevel.toFloat() / stand.xpLevelGrootte.coerceAtLeast(1) },
                modifier = Modifier.fillMaxWidth().height(8.dp),
                drawStopIndicator = {},
            )
            // Badge-plekken: behaalde badges (nieuwste eerst), lege plekken als rondje
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                val getoond = stand.behaald.reversed().take(stand.badgePlekken)
                repeat(stand.badgePlekken) { i ->
                    BadgeRondje(getoond.getOrNull(i), klein = true)
                }
                Spacer(Modifier.weight(1f))
                val klaar = stand.uitdagingen.count { it.klaar }
                if (stand.uitdagingen.isNotEmpty()) {
                    Text("✅ $klaar/${stand.uitdagingen.size}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun BadgeRondje(badge: Badge?, klein: Boolean, behaald: Boolean = true) {
    val maat = if (klein) 28.dp else 52.dp
    Box(
        Modifier.size(maat)
            .background(if (badge != null && behaald) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant, CircleShape)
            .then(if (badge == null) Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        if (badge != null) {
            Text(info(badge).emoji, fontSize = if (klein) 14.sp else 26.sp, modifier = Modifier.alpha(if (behaald) 1f else 0.35f))
        }
    }
}

// ---------- Paletkeuze ----------

/** Rondjes per palet; nog niet vrijgespeeld = doorzichtig met "Vanaf level N". */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PaletKiezer(level: Int, gekozen: Palet, onKies: (Palet) -> Unit) {
    val donker = isSystemInDarkTheme()
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
        Palet.entries.forEach { p ->
            val vrij = level >= p.vanafLevel
            Column(
                Modifier.width(76.dp).clickable(enabled = vrij) { onKies(p) }.alpha(if (vrij) 1f else 0.4f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    Modifier.size(40.dp).background(paletVoorbeeld(p, donker), CircleShape)
                        .then(if (p == gekozen) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier),
                    contentAlignment = Alignment.Center
                ) {
                    if (!vrij) Text("🔒", fontSize = 16.sp)
                }
                Text(stringResource(paletNaam(p)), style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
                if (!vrij) Text(stringResource(R.string.vanaf_level, p.vanafLevel), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

// ---------- Level omhoog ----------

/** Banner bovenaan het scherm na een nieuw level, met wat er vrijkwam. Tik om te sluiten. */
@Composable
fun LevelOmhoogMelding(level: Int?, onSluit: () -> Unit) {
    AnimatedVisibility(
        visible = level != null,
        enter = slideInVertically { -it },
        exit = slideOutVertically { -it },
    ) {
        val l = level ?: return@AnimatedVisibility
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            shadowElevation = 6.dp,
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(12.dp).clickable(onClick = onSluit)
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("🎉", fontSize = 32.sp)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(stringResource(R.string.level_omhoog), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.level_omhoog_uitleg, l), style = MaterialTheme.typography.bodyMedium)
                    Spel.nieuwOpLevel(l).forEach { p ->
                        Text(stringResource(R.string.nieuw_palet, stringResource(paletNaam(p))), style = MaterialTheme.typography.bodyMedium)
                    }
                    if (Spel.badgePlekken(l) > Spel.badgePlekken(l - 1)) {
                        Text(stringResource(R.string.nieuwe_badge_plek), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

// ---------- Prestatiesscherm ----------

class PrestatiesViewModel(spel: GamificatieRepository, private val instellingen: InstellingenRepository) : ViewModel() {
    val stand: StateFlow<Spelstand> = spel.stand.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Spelstand())
    val inst: StateFlow<Instellingen?> = instellingen.instellingen.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    fun zetPalet(p: Palet) { viewModelScope.launch { instellingen.zetPalet(p) } }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val c = (this[APPLICATION_KEY] as DocuMindApp).container
                PrestatiesViewModel(c.gamificatie, c.instellingenRepository)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PrestatiesScherm(onTerug: () -> Unit, viewModel: PrestatiesViewModel = viewModel(factory = PrestatiesViewModel.Factory)) {
    val stand by viewModel.stand.collectAsStateWithLifecycle()
    val inst by viewModel.inst.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.prestaties)) },
                navigationIcon = {
                    IconButton(onClick = onTerug) { Icon(painterResource(R.drawable.ic_terug), contentDescription = stringResource(R.string.terug)) }
                }
            )
        }
    ) { binnen ->
        Column(
            Modifier.padding(binnen).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (inst?.gamificatie == false) {
                Text(stringResource(R.string.gamificatie_uit), style = MaterialTheme.typography.bodyLarge)
                return@Column
            }
            // Level en XP
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.level_x, stand.level), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        if (stand.reeks > 0) Text("🔥 " + pluralStringResource(R.plurals.reeks_kort, stand.reeks, stand.reeks), style = MaterialTheme.typography.titleSmall)
                    }
                    LinearProgressIndicator(
                        progress = { stand.xpInLevel.toFloat() / stand.xpLevelGrootte.coerceAtLeast(1) },
                        modifier = Modifier.fillMaxWidth().height(10.dp), drawStopIndicator = {},
                    )
                    Text(
                        stringResource(R.string.xp_voortgang, stand.xpInLevel, stand.xpLevelGrootte) + " · " + stringResource(R.string.xp_totaal, stand.totaalXp),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Dagelijkse uitdagingen
            Kop(stringResource(R.string.uitdagingen_vandaag), stringResource(R.string.uitdagingen_uitleg))
            stand.uitdagingen.forEach { u ->
                ElevatedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text((if (u.klaar) "✅ " else "") + u.uitdaging.titel, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            Text(
                                if (u.klaar) stringResource(R.string.uitdaging_klaar) else stringResource(R.string.uitdaging_bonus, u.uitdaging.xp),
                                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (u.gedaan.toFloat() / u.uitdaging.doel).coerceAtMost(1f) },
                            modifier = Modifier.fillMaxWidth().height(6.dp), drawStopIndicator = {},
                        )
                        Text("${minOf(u.gedaan, u.uitdaging.doel)} / ${u.uitdaging.doel}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            // Badges
            Kop(stringResource(R.string.badges), pluralStringResource(R.plurals.badge_plekken, stand.badgePlekken, stand.badgePlekken))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Badge.entries.forEach { b ->
                    val behaald = stand.badges[b] == true
                    Column(Modifier.width(96.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        BadgeRondje(b, klein = false, behaald = behaald)
                        Text(stringResource(info(b).naam), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center,
                            color = if (behaald) Color.Unspecified else MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(stringResource(info(b).uitleg), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            // Kleurenpaletten
            Kop(stringResource(R.string.kleurenpaletten), null)
            inst?.let { PaletKiezer(stand.level, it.palet, viewModel::zetPalet) }

            // Uitleg
            Kop(stringResource(R.string.hoe_verdien_je_xp), stringResource(R.string.xp_uitleg))
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun Kop(titel: String, uitleg: String?) {
    Column {
        Text(titel, style = MaterialTheme.typography.titleLarge)
        if (uitleg != null) Text(uitleg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
