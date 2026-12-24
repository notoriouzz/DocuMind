package nl.documind.app.ui.chat

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.provider.Settings
import androidx.annotation.ArrayRes
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import nl.documind.app.rag.Bron
import nl.documind.app.rag.Bronvraag
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.material3.SuggestionChip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import nl.documind.app.R
import nl.documind.app.ui.Kaart
import nl.documind.app.ui.Lijn
import nl.documind.app.ai.Gesprekregels
import nl.documind.app.ai.ModelStand
import nl.documind.app.ai.Spraak
import nl.documind.app.ui.Kopje
import nl.documind.app.ui.Regel
import nl.documind.app.ui.RuimteVoorPil
import nl.documind.app.ui.documenten.BevestigDialoog
import nl.documind.app.navigation.Chat
import nl.documind.app.ui.documenten.NaamDialoog
import nl.documind.app.ui.viewer.LosVoorlezenBalk
import nl.documind.app.ui.viewer.LosVoorlezenKnop
import nl.documind.app.ui.viewer.LosseTekst
import java.text.DateFormat
import java.util.Date

// ---------- Lijst met gesprekken ----------

/** Alle gesprekken als regels, met hernoemen en verwijderen. Onderdeel van het scherm Zoeken. */
@Composable
fun Gesprekken(onOpen: (Long) -> Unit, onAiToevoegen: () -> Unit, viewModel: ChatLijstViewModel = viewModel(factory = ChatLijstViewModel.Factory)) {
    val gesprekken by viewModel.gesprekken.collectAsStateWithLifecycle()
    val model by viewModel.model.collectAsStateWithLifecycle()
    var verwijderen by rememberSaveable { mutableStateOf<Long?>(null) }
    var hernoemen by rememberSaveable { mutableStateOf<Long?>(null) }
    val geenModel = model.stand == ModelStand.GEEN_MODEL

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 8.dp, bottom = RuimteVoorPil + 8.dp)) {
        if (geenModel) item { Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) { GeenModelKaart(onAiToevoegen) } }
        else item { Regel(R.drawable.ic_onderdeel_chat, stringResource(R.string.nieuw_gesprek), uitleg = stringResource(R.string.nieuw_gesprek_uitleg)) { onOpen(0) } }
        if (!gesprekken.isNullOrEmpty()) item { Kopje(stringResource(R.string.gesprekken)) }
        items(gesprekken.orEmpty(), key = { it.id }) { g ->
            var menu by remember { mutableStateOf(false) }
            Row(
                Modifier.fillMaxWidth().clickable(role = Role.Button) { onOpen(g.id) }.padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(g.titel, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    g.laatste?.let {
                        Text(it.replace('\n', ' '), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Text(
                        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(g.gewijzigdOp)),
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(painterResource(R.drawable.ic_meer), stringResource(R.string.meer_opties, g.titel)) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.hernoemen)) },
                            leadingIcon = { Icon(painterResource(R.drawable.ic_bewerken), null) },
                            onClick = { menu = false; hernoemen = g.id }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.verwijderen), color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(painterResource(R.drawable.ic_prullenbak), null, tint = MaterialTheme.colorScheme.error) },
                            onClick = { menu = false; verwijderen = g.id }
                        )
                    }
                }
            }
            Lijn()
        }
    }

    verwijderen?.let { id ->
        val titel = gesprekken?.firstOrNull { it.id == id }?.titel.orEmpty()
        BevestigDialoog(
            titel = stringResource(R.string.gesprek_verwijderen),
            tekst = stringResource(R.string.gesprek_verwijderen_uitleg, titel),
            knop = stringResource(R.string.verwijderen),
            onBevestig = { viewModel.verwijder(id); verwijderen = null },
            onAnnuleer = { verwijderen = null },
        )
    }
    hernoemen?.let { id ->
        NaamDialoog(
            titel = stringResource(R.string.hernoemen), label = stringResource(R.string.titel),
            begin = gesprekken?.firstOrNull { it.id == id }?.titel.orEmpty(),
            onBevestig = { viewModel.hernoem(id, it); hernoemen = null }, onAnnuleer = { hernoemen = null },
        )
    }
}

@Composable
internal fun GeenModelKaart(onAiToevoegen: () -> Unit) {
    Kaart {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.chat_geen_model_titel), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.chat_geen_model_uitleg), style = MaterialTheme.typography.bodyMedium)
            Button(onClick = onAiToevoegen) { Text(stringResource(R.string.ai_toevoegen)) }
        }
    }
}

// ---------- Eén gesprek ----------

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChatScherm(
    onTerug: () -> Unit,
    onAiToevoegen: () -> Unit,
    onBron: (documentId: Long, pagina: Int) -> Unit,
    viewModel: ChatViewModel = viewModel(factory = ChatViewModel.Factory),
) {
    val berichten by viewModel.berichten.collectAsStateWithLifecycle()
    val gesprek by viewModel.gesprek.collectAsStateWithLifecycle()
    val titels by viewModel.titels.collectAsStateWithLifecycle()
    val bereik by viewModel.bereik.collectAsStateWithLifecycle()
    val documentId by viewModel.documentId.collectAsStateWithLifecycle()
    val pagina by viewModel.pagina.collectAsStateWithLifecycle()
    val inspreken by viewModel.inspreken.collectAsStateWithLifecycle()
    val ingesproken by viewModel.ingesproken.collectAsStateWithLifecycle()
    val metDocumenten = bereik != Bereik.ALGEMEEN
    val documentTitel = titels[documentId]
    val samenvatting by viewModel.samenvatting.collectAsStateWithLifecycle()
    val lopend by viewModel.lopend.collectAsStateWithLifecycle()
    val fout by viewModel.fout.collectAsStateWithLifecycle()
    val model by viewModel.model.collectAsStateWithLifecycle()
    var invoer by rememberSaveable { mutableStateOf("") }
    // Ingesproken vraag: komt in het invoerveld, zodat je hem kunt nakijken voor je verstuurt
    LaunchedEffect(Unit) { viewModel.stuurMeegegevenVraag() }
    LaunchedEffect(ingesproken) { ingesproken?.let { invoer = it; viewModel.vraagOvergenomen() } }
    val context = LocalContext.current
    var microfoonUit by rememberSaveable { mutableStateOf(false) }
    @SuppressLint("MissingPermission") // alleen na toestemming
    val vraagMicrofoon = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { mag ->
        if (mag) viewModel.startInspreken() else microfoonUit = true
    }
    val lijst = rememberLazyListState()
    val bezig = lopend != null
    val nieuw = gesprek == null && berichten.isEmpty() && !bezig

    // Steeds naar het nieuwste bericht (ook terwijl het antwoord groeit)
    val aantal = berichten.size + if (bezig) 1 else 0
    LaunchedEffect(aantal, lopend?.tekst?.length) { if (aantal > 0) lijst.scrollToItem(aantal - 1, Int.MAX_VALUE / 2) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(gesprek?.titel ?: stringResource(R.string.nieuw_gesprek), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onTerug) { Icon(painterResource(R.drawable.ic_terug), stringResource(R.string.terug)) } },
            )
        },
    ) { binnen ->
        Column(Modifier.padding(binnen).fillMaxSize().imePadding()) {
            LazyColumn(
                state = lijst,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (model.stand == ModelStand.GEEN_MODEL) item { GeenModelKaart(onAiToevoegen) }
                samenvatting?.let { tekst ->
                    item { Text(stringResource(R.string.chat_label_document, documentTitel.orEmpty()), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary) }
                    item { Bel(tekst, vanGebruiker = false) }
                    if (model.stand != ModelStand.GEEN_MODEL) item { Voorbeeldvragen(R.array.chat_voorbeelden_samenvatting) { invoer = it } }
                }
                if (nieuw && samenvatting == null && model.stand != ModelStand.GEEN_MODEL) item {
                    Column(Modifier.padding(4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.chat_waarover), style = MaterialTheme.typography.titleSmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (documentTitel != null && pagina >= 0) FilterChip(
                                selected = bereik == Bereik.PAGINA, onClick = { viewModel.zetBereik(Bereik.PAGINA) },
                                label = { Text(stringResource(R.string.chat_pagina, pagina + 1)) },
                            )
                            if (documentTitel != null) FilterChip(
                                selected = bereik == Bereik.DOCUMENT, onClick = { viewModel.zetBereik(Bereik.DOCUMENT) },
                                label = { Text(stringResource(R.string.chat_dit_document, documentTitel), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.widthIn(max = 300.dp),
                            )
                            FilterChip(selected = bereik == Bereik.ALLE, onClick = { viewModel.zetBereik(Bereik.ALLE) }, label = { Text(stringResource(if (documentTitel != null) R.string.chat_alle_documenten else R.string.chat_mijn_documenten)) })
                            FilterChip(selected = bereik == Bereik.ALGEMEEN, onClick = { viewModel.zetBereik(Bereik.ALGEMEEN) }, label = { Text(stringResource(R.string.chat_algemeen)) })
                        }
                        Text(
                            stringResource(
                                when (bereik) {
                                    Bereik.PAGINA -> R.string.chat_uitleg_pagina
                                    Bereik.ALGEMEEN -> R.string.chat_uitleg
                                    else -> R.string.chat_uitleg_documenten
                                }
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium
                        )
                        // Voorbeeldvragen: tik = de vraag staat in het invoerveld (je kunt hem nog aanpassen)
                        Voorbeeldvragen(
                            when (bereik) {
                                Bereik.PAGINA -> R.array.chat_voorbeelden_pagina
                                Bereik.ALGEMEEN -> R.array.chat_voorbeelden_algemeen
                                else -> R.array.chat_voorbeelden_documenten
                            }
                        ) { invoer = it }
                    }
                }
                if (!nieuw && metDocumenten) item {
                    Text(
                        if (bereik == Bereik.PAGINA && documentTitel != null) stringResource(R.string.chat_label_pagina, pagina + 1, documentTitel)
                        else if (bereik == Bereik.DOCUMENT && documentTitel != null) stringResource(R.string.chat_label_document, documentTitel)
                        else stringResource(R.string.chat_label_documenten), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
                items(berichten, key = { it.id }) { b ->
                    val bronnen = Bronvraag.lees(b.bronnen)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Bel(ChatViewModel.zichtbaar(b), b.vanGebruiker)
                        if (bronnen.isNotEmpty()) Bronknoppen(b.tekst, bronnen, titels, onBron)
                        if (!b.vanGebruiker) LosVoorlezenKnop(LosseTekst(Chat(b.gesprekId), R.string.ai_antwoord, b.id), gesprek?.titel.orEmpty()) { Gesprekregels.voorTeLezen(b.tekst) }
                    }
                }
                lopend?.let { l ->
                    item(key = "lopend") {
                        if (l.tekst.isEmpty()) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
                                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.size(10.dp))
                                Text(
                                    stringResource(
                                        when {
                                            l.zoekt -> R.string.chat_zoekt
                                            model.stand == ModelStand.LADEN || model.stand == ModelStand.NIET_GELADEN -> R.string.model_status_laden
                                            bereik == Bereik.PAGINA -> R.string.chat_bekijkt_pagina
                                            l.bronnen.isNotEmpty() -> R.string.chat_leest
                                            else -> R.string.chat_denkt_na
                                        }
                                    ),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else Bel(Bronvraag.metPaginas(l.tekst, l.bronnen), vanGebruiker = false)
                    }
                }
                fout?.let { item { Text(stringResource(R.string.chat_fout, it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) } }
            }

            LosVoorlezenBalk(Modifier.padding(horizontal = 12.dp))
            // Invoer onderaan
            val praat = inspreken
            if (praat != null) InspreekBalk(praat, onKlaar = viewModel::klaarMetInspreken, onAnnuleer = viewModel::annuleerInspreken)
            else Row(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                OutlinedTextField(
                    value = invoer, onValueChange = { invoer = it },
                    placeholder = { Text(stringResource(when (bereik) {
                        Bereik.PAGINA -> R.string.chat_vraag_pagina
                        Bereik.DOCUMENT -> R.string.samenvatting_vraag
                        Bereik.ALGEMEEN -> R.string.chat_typ_vraag
                        else -> R.string.chat_vraag_documenten
                    })) },
                    maxLines = 5,
                    enabled = model.stand != ModelStand.GEEN_MODEL,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.size(8.dp))
                if (bezig) {
                    FilledIconButton(onClick = viewModel::stop, modifier = Modifier.size(52.dp)) {
                        Icon(painterResource(R.drawable.ic_stop), stringResource(R.string.chat_stop))
                    }
                } else if (invoer.isBlank()) {
                    // Leeg veld: inspreken in plaats van versturen
                    FilledTonalIconButton(
                        onClick = { vraagMicrofoon.launch(Manifest.permission.RECORD_AUDIO) },
                        enabled = model.stand != ModelStand.GEEN_MODEL,
                        modifier = Modifier.size(52.dp),
                    ) { Icon(painterResource(R.drawable.ic_microfoon), stringResource(R.string.chat_inspreken)) }
                } else {
                    FilledIconButton(
                        onClick = { viewModel.stuur(invoer); invoer = "" },
                        enabled = model.stand != ModelStand.GEEN_MODEL,
                        modifier = Modifier.size(52.dp),
                    ) { Icon(painterResource(R.drawable.ic_versturen), stringResource(R.string.chat_versturen)) }
                }
            }
        }
    }

    if (microfoonUit) AlertDialog(
        onDismissRequest = { microfoonUit = false },
        title = { Text(stringResource(R.string.microfoon_uit)) },
        text = { Text(stringResource(R.string.microfoon_uit_uitleg)) },
        confirmButton = {
            TextButton(onClick = {
                microfoonUit = false
                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri()))
            }) { Text(stringResource(R.string.naar_instellingen)) }
        },
        dismissButton = { TextButton(onClick = { microfoonUit = false }) { Text(stringResource(R.string.annuleren)) } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Voorbeeldvragen(@ArrayRes vragen: Int, onKies: (String) -> Unit) {
    Text(stringResource(R.string.chat_voorbeelden), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        stringArrayResource(vragen).forEach { vraag -> SuggestionChip(onClick = { onKies(vraag) }, label = { Text(vraag) }) }
    }
}

/** In plaats van het invoerveld zolang je praat, en daarna terwijl het model de vraag uitschrijft. */
@Composable
private fun InspreekBalk(stand: Inspreken, onKlaar: () -> Unit, onAnnuleer: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (stand.schrijft) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        else Icon(painterResource(R.drawable.ic_microfoon), null, tint = MaterialTheme.colorScheme.error)
        Text(
            if (stand.schrijft) stringResource(R.string.chat_schrijft_uit) else stringResource(R.string.chat_luistert, stand.seconden, Spraak.MAX_SECONDEN),
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onAnnuleer) { Text(stringResource(R.string.annuleren)) }
        if (!stand.schrijft) FilledIconButton(onClick = onKlaar, modifier = Modifier.size(52.dp)) {
            Icon(painterResource(R.drawable.ic_vinkje), stringResource(R.string.chat_klaar_met_praten))
        }
    }
}

/**
 * Bronnen onder een antwoord: de fragmenten die het model noemt (of alle, als het er geen noemt).
 * Tik = de viewer opent op die pagina.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Bronknoppen(antwoord: String, bronnen: List<Bron>, titels: Map<Long, String>, onBron: (Long, Int) -> Unit) {
    val genoemd = Bronvraag.genoemd(antwoord)
    val getoond = bronnen.filterIndexed { i, _ -> genoemd.isEmpty() || (i + 1) in genoemd }
        .distinctBy { it.documentId to it.paginaVan }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        getoond.forEach { b ->
            AssistChip(
                onClick = { onBron(b.documentId, b.paginaVan) },
                label = {
                    Text(
                        (titels[b.documentId]?.let { "$it · " } ?: "") + Bronvraag.paginaLabel(b.paginaVan, b.paginaTot),
                        maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium
                    )
                },
                leadingIcon = { Icon(painterResource(R.drawable.ic_onderdeel_documenten), null, Modifier.size(16.dp)) },
                modifier = Modifier.widthIn(max = 300.dp),
            )
        }
    }
}

/** Tekstballon: vragen rechts (eigen kleur), antwoorden links. Antwoorden zijn selecteerbaar om te kopiëren. */
@Composable
private fun Bel(tekst: String, vanGebruiker: Boolean) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (vanGebruiker) Arrangement.End else Arrangement.Start) {
        Surface(
            color = if (vanGebruiker) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = if (vanGebruiker) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
            shape = RoundedCornerShape(
                topStart = 18.dp, topEnd = 18.dp,
                bottomStart = if (vanGebruiker) 18.dp else 4.dp, bottomEnd = if (vanGebruiker) 4.dp else 18.dp,
            ),
            modifier = Modifier.widthIn(max = 320.dp),
        ) {
            SelectionContainer {
                Text(
                    if (vanGebruiker) androidx.compose.ui.text.AnnotatedString(tekst) else Gesprekregels.opmaak(tekst),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }
    }
}
