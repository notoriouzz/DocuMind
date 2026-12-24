package nl.documind.app.ui.studeren

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import nl.documind.app.R
import nl.documind.app.ui.Regel
import nl.documind.app.ui.Kaart
import nl.documind.app.ui.metAfbreken
import androidx.compose.material3.LocalTextStyle
import androidx.compose.foundation.text.TextAutoSize
import nl.documind.app.ai.Gesprekregels
import nl.documind.app.ai.ModelStand
import nl.documind.app.data.db.SamenvattingDeel
import nl.documind.app.data.db.SamenvattingRegel
import nl.documind.app.data.db.VerwerkStatus
import nl.documind.app.rag.Bronvraag
import nl.documind.app.study.Keuze
import nl.documind.app.study.Samenvatplan
import nl.documind.app.study.Samenvatter
import nl.documind.app.ui.Delen
import nl.documind.app.ui.chat.GeenModelKaart
import nl.documind.app.ui.documenten.BevestigDialoog
import nl.documind.app.navigation.Samenvatting
import nl.documind.app.ui.documenten.NaamDialoog
import nl.documind.app.ui.viewer.LosVoorlezenBalk
import nl.documind.app.ui.viewer.LosVoorlezenKnop
import nl.documind.app.ui.viewer.LosseTekst
import nl.documind.app.ui.instellingen.Uitklapkaart
import nl.documind.app.work.Studiesoort

/** Alles wat je hebt laten samenvatten, als compacte lijst. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SamenvattingenScherm(
    onTerug: () -> Unit,
    onOpen: (id: Long) -> Unit,
    onNieuw: (documentId: Long) -> Unit,
    viewModel: SamenvattingenViewModel = viewModel(factory = SamenvattingenViewModel.Factory),
) {
    val regels by viewModel.regels.collectAsStateWithLifecycle()
    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.samenvattingen)) }, navigationIcon = { Terugknop(onTerug) }) },
        floatingActionButton = {
            FloatingActionButton(onClick = { onNieuw(viewModel.documentId) }) { Icon(painterResource(R.drawable.ic_toevoegen), stringResource(R.string.samenvatting_nieuw)) }
        },
    ) { binnen ->
        val lijst = regels ?: return@Scaffold
        LazyColumn(Modifier.padding(binnen).fillMaxSize(), contentPadding = PaddingValues(bottom = 88.dp)) {
            if (lijst.isEmpty()) item { Grijs(stringResource(R.string.samenvattingen_leeg), Modifier.padding(16.dp)) }
            items(lijst, key = { it.samenvatting.id }) { r ->
                Row(
                    Modifier.fillMaxWidth().clickable(role = Role.Button) { onOpen(r.samenvatting.id) }.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(r.samenvatting.naam, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Grijs(onderregel(r), maxRegels = 2)
                    }
                    if (!r.samenvatting.klaar) Text(
                        stringResource(R.string.samenvatting_niet_af), style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 12.dp)
                    )
                }
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            }
        }
    }
}

/** Document, dan hoofdstukken aanvinken of pagina's invullen; naam, duur en de knop staan vast onderin. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NieuweStudieScherm(
    onTerug: () -> Unit,
    onAiToevoegen: () -> Unit,
    onEerdere: (documentId: Long) -> Unit,
    onGemaakt: (id: Long) -> Unit,
    viewModel: NieuweStudieViewModel = viewModel(factory = NieuweStudieViewModel.Factory),
) {
    val model by viewModel.model.collectAsStateWithLifecycle()
    val documenten by viewModel.documenten.collectAsStateWithLifecycle()
    val eerdere by viewModel.eerdere.collectAsStateWithLifecycle()
    val document = viewModel.document
    LaunchedEffect(viewModel.gemaakt) { viewModel.gemaakt?.let(onGemaakt) }
    val hoofdstukken = viewModel.hoofdstukken
    val flashcards = viewModel.soort == Studiesoort.FLASHCARDS
    val geenModel = !flashcards && model.stand == ModelStand.GEEN_MODEL
    val titel = if (flashcards) R.string.flashcards_nieuw else R.string.samenvatting_nieuw
    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(titel)) }, navigationIcon = { Terugknop(onTerug) }) },
        // Bij pagina's blijft de balk staan, anders springt hij weg terwijl je een getal wijzigt
        bottomBar = { if (!geenModel && !viewModel.zonderTekst && (viewModel.keuze != null || viewModel.opPaginas && document?.verwerkStatus == VerwerkStatus.KLAAR.name)) Maakbalk(viewModel) { viewModel.maak(onGemaakt) } },
    ) { binnen ->
        if (viewModel.meteen) {
            Column(Modifier.padding(binnen).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Grijs(stringResource(R.string.samenvatting_begint))
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            return@Scaffold
        }
        LazyColumn(Modifier.padding(binnen).fillMaxSize(), contentPadding = PaddingValues(bottom = 12.dp)) {
            if (geenModel) { item { Column(Modifier.padding(16.dp)) { GeenModelKaart(onAiToevoegen) } }; return@LazyColumn }
            val alle = documenten ?: return@LazyColumn
            if (alle.isEmpty()) { item { Grijs(stringResource(R.string.samenvattingen_geen_documenten), Modifier.padding(16.dp)) }; return@LazyColumn }
            item {
                var open by rememberSaveable { mutableStateOf(false) }
                ExposedDropdownMenuBox(open, onExpandedChange = { open = it }, modifier = Modifier.padding(horizontal = 16.dp)) {
                    OutlinedTextField(
                        value = document?.titel.orEmpty(), onValueChange = {}, readOnly = true, singleLine = true,
                        label = { Text(stringResource(R.string.samenvatting_document)) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(open) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                    )
                    ExposedDropdownMenu(open, onDismissRequest = { open = false }) {
                        alle.forEach { d -> DropdownMenuItem(text = { Text(d.titel) }, onClick = { open = false; viewModel.kies(d) }) }
                    }
                }
            }
            if (document == null) return@LazyColumn
            if (eerdere > 0) item { Regel(R.drawable.ic_onderdeel_samenvatting, stringResource(R.string.samenvattingen_eerder), eerdere) { onEerdere(document.id) } }
            if (document.verwerkStatus != VerwerkStatus.KLAAR.name) { item { Grijs(stringResource(R.string.samenvatting_wacht_op_tekst), Modifier.padding(16.dp)) }; return@LazyColumn }
            if (hoofdstukken == null) return@LazyColumn
            if (viewModel.zonderTekst) { item { Text(stringResource(R.string.samenvatting_zonder_tekst), Modifier.padding(16.dp)) }; return@LazyColumn }
            if (hoofdstukken.isEmpty()) item { Grijs(stringResource(R.string.samenvatting_geen_hoofdstukken), Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp)) }
            else item {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 4.dp)) {
                    listOf(R.string.samenvatting_hoofdstukken to false, R.string.samenvatting_paginas_kiezen to true).forEachIndexed { i, (naam, opPaginas) ->
                        SegmentedButton(viewModel.opPaginas == opPaginas, onClick = { viewModel.zetOpPaginas(opPaginas) }, shape = SegmentedButtonDefaults.itemShape(i, 2), icon = {}) {
                            Text(stringResource(naam), maxLines = 1, autoSize = TextAutoSize.StepBased(maxFontSize = LocalTextStyle.current.fontSize))
                        }
                    }
                }
            }
            if (viewModel.opPaginas) item { Paginakeuze(viewModel, document.aantalPaginas) } else hoofdstukkeuze(viewModel)
        }
    }
}

/** Aanvinklijst. Een gedeeld voorvoegsel ("Nota van toelichting ›") staat één keer als tussenkop. */
private fun LazyListScope.hoofdstukkeuze(viewModel: NieuweStudieViewModel) {
    val hoofdstukken = viewModel.hoofdstukken.orEmpty()
    /** Onder welke tussenkop; de tekst vóór het eerste hoofdstuk van zo'n onderdeel staat er ook onder, als "Begin". */
    fun groep(i: Int): String {
        val eigen = hoofdstukken[i].titel
        val volgende = hoofdstukken.getOrNull(i + 1)?.titel?.substringBeforeLast(Samenvatplan.PIJL, "")
        return if (eigen == volgende) eigen else eigen.substringBeforeLast(Samenvatplan.PIJL, "")
    }
    item {
        val stand = when (viewModel.gekozen.size) { 0 -> ToggleableState.Off; hoofdstukken.size -> ToggleableState.On; else -> ToggleableState.Indeterminate }
        Row(
            Modifier.fillMaxWidth().triStateToggleable(stand, role = Role.Checkbox) { viewModel.alles(stand != ToggleableState.On) }.heightIn(min = 48.dp).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TriStateCheckbox(stand, onClick = null)
            Text(stringResource(R.string.samenvatting_alles), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 12.dp))
        }
        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
    }
    itemsIndexed(hoofdstukken) { i, h ->
        val groep = groep(i)
        if (groep.isNotEmpty() && (i == 0 || groep(i - 1) != groep)) {
            Text(groep, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 16.dp, top = 12.dp))
        }
        val aan = i in viewModel.gekozen
        Row(
            Modifier.fillMaxWidth().toggleable(aan, role = Role.Checkbox) { viewModel.wissel(i) }.heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(aan, onCheckedChange = null)
            Text(
                if (h.titel == groep) Samenvatplan.BEGIN else h.titel.substringAfterLast(Samenvatplan.PIJL), style = MaterialTheme.typography.bodyMedium.metAfbreken(),
                maxLines = 4, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(horizontal = 12.dp)
            )
            Grijs(Bronvraag.paginaLabel(h.paginaVan, h.paginaTot))
        }
    }
}

@Composable
private fun Paginakeuze(viewModel: NieuweStudieViewModel, aantal: Int) {
    Column(Modifier.padding(start = 16.dp, top = 8.dp, end = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val fout = viewModel.keuze == null
            val cijfers = KeyboardOptions(keyboardType = KeyboardType.Number)
            OutlinedTextField(viewModel.van, viewModel::zetVan, Modifier.weight(1f), label = { Text(stringResource(R.string.samenvatting_van)) }, singleLine = true, isError = fout, keyboardOptions = cijfers)
            OutlinedTextField(viewModel.tot, viewModel::zetTot, Modifier.weight(1f), label = { Text(stringResource(R.string.samenvatting_tot)) }, singleLine = true, isError = fout, keyboardOptions = cijfers)
        }
        Grijs(stringResource(R.string.samenvatting_bereik, aantal))
    }
}

@Composable
private fun Maakbalk(viewModel: NieuweStudieViewModel, onMaak: () -> Unit) {
    Surface(tonalElevation = 3.dp) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(viewModel.naam, viewModel::zetNaam, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.naam)) }, singleLine = true)
            viewModel.fout?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            val flashcards = viewModel.soort == Studiesoort.FLASHCARDS
            val eigen = viewModel.eigenVragen?.size
            if (flashcards && eigen != null) Text(
                if (eigen == 0) stringResource(R.string.flashcards_geen) else pluralStringResource(R.plurals.flashcards_eigen, eigen, eigen),
                style = MaterialTheme.typography.bodyMedium,
            )
            val minuten = viewModel.minuten
            if (minuten != null && minuten >= LANG) Grijs(stringResource(R.string.samenvatting_lang))
            Row(verticalAlignment = Alignment.CenterVertically) {
                val paginas = pluralStringResource(R.plurals.samenvatting_paginas, viewModel.paginas, viewModel.paginas)
                Grijs(if (viewModel.keuze == null) "" else if (minuten == null) paginas else paginas + " · " + pluralStringResource(R.plurals.samenvatting_minuten, minuten, minuten), Modifier.weight(1f))
                Button(onClick = onMaak, enabled = viewModel.keuze != null && (!flashcards || (eigen ?: 0) > 0)) { Text(stringResource(if (flashcards) R.string.flashcards_maken else R.string.samenvatting_maken)) }
            }
        }
    }
}

/** Vanaf zoveel minuten waarschuwt het scherm voor warmte en accu. */
private const val LANG = 10

/** Lezen: eerst kort, daaronder per hoofdstuk en per deel uit te klappen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SamenvattingScherm(
    onTerug: () -> Unit,
    onPagina: (documentId: Long, pagina: Int) -> Unit,
    onVraag: (samenvattingId: Long) -> Unit,
    viewModel: SamenvattingViewModel = viewModel(factory = SamenvattingViewModel.Factory),
) {
    val regel by viewModel.regel.collectAsStateWithLifecycle()
    val delen by viewModel.delen.collectAsStateWithLifecycle()
    val werk by viewModel.werk.collectAsStateWithLifecycle()
    var menu by rememberSaveable { mutableStateOf(false) }
    var hernoemen by rememberSaveable { mutableStateOf(false) }
    var wissen by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val r = regel
    val naar = { pagina: Int -> if (r != null) onPagina(r.samenvatting.documentId, pagina) }

    val hoofdstukken = delen.filter { it.laag == Samenvatter.HOOFDSTUK }
    val stukken = delen.filter { it.laag == Samenvatter.DEEL_LAAG }
    val kort = delen.firstOrNull { it.laag == Samenvatter.GEHEEL } ?: hoofdstukken.singleOrNull()?.takeIf { r?.samenvatting?.klaar == true }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(r?.samenvatting?.naam.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { Terugknop(onTerug) },
                actions = {
                    if (r != null && hoofdstukken.isNotEmpty()) LosVoorlezenKnop(LosseTekst(Samenvatting(r.samenvatting.id), R.string.samenvatting), r.samenvatting.naam) {
                        val los = if (kort != null && hoofdstukken.size == 1) emptyList() else hoofdstukken
                        Gesprekregels.voorTeLezen((listOfNotNull(kort?.tekst) + los.map { Samenvatplan.omgekeerd(it.titel) + "\n" + it.tekst }).joinToString("\n"))
                    }
                    IconButton(onClick = { menu = true }) { Icon(painterResource(R.drawable.ic_meer), stringResource(R.string.meer_opties, r?.samenvatting?.naam.orEmpty())) }
                    DropdownMenu(menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.samenvatting_naam_wijzigen)) }, leadingIcon = { Icon(painterResource(R.drawable.ic_bewerken), null) }, onClick = { menu = false; hernoemen = true })
                        if (r != null && hoofdstukken.isNotEmpty()) DropdownMenuItem(
                            text = { Text(stringResource(R.string.delen)) }, leadingIcon = { Icon(painterResource(R.drawable.ic_delen), null) },
                            onClick = { menu = false; Delen.tekst(context, r.samenvatting.naam, alsTekst(r, kort, hoofdstukken)) }
                        )
                        DropdownMenuItem(text = { Text(stringResource(R.string.verwijderen)) }, leadingIcon = { Icon(painterResource(R.drawable.ic_prullenbak), null) }, onClick = { menu = false; wissen = true })
                    }
                },
            )
        },
        bottomBar = {
            Column(Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LosVoorlezenBalk()
                if (r?.samenvatting?.klaar == true) Vraagveld { onVraag(r.samenvatting.id) }
            }
        },
    ) { binnen ->
        if (r == null) return@Scaffold
        LazyColumn(Modifier.padding(binnen).fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Grijs(onderregel(r), Modifier.clickable(role = Role.Button) { naar(r.samenvatting.paginaVan) }.padding(vertical = 4.dp))
            }
            if (!r.samenvatting.klaar) item { Voortgang(werk, viewModel::stop, viewModel::verder) }
            if (kort != null) item {
                Kaart {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.samenvatting_kort), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        Punten(kort.tekst)
                        Text(stringResource(R.string.samenvatting_controleer), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            val los = if (kort != null && hoofdstukken.size == 1) emptyList() else hoofdstukken // staat al bij "In het kort"
            items(los, key = { "h${it.volgorde}" }) { h ->
                Uitklapkaart(Samenvatplan.omgekeerd(h.titel).ifEmpty { Samenvatplan.BEGIN }) {
                    Paginaknop(h, naar)
                    Punten(h.tekst)
                    stukken.filter { it.hoofdstuk == h.volgorde }.takeIf { it.isNotEmpty() }?.let { d ->
                        HorizontalDivider()
                        Text(stringResource(R.string.samenvatting_uitgebreid), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        d.forEach { deel -> Paginaknop(deel, naar); Punten(deel.tekst) }
                    }
                }
            }
            if (los.isEmpty() && stukken.isNotEmpty()) item(key = "uitgebreid") {
                Uitklapkaart(stringResource(R.string.samenvatting_uitgebreid)) { stukken.forEach { deel -> Paginaknop(deel, naar); Punten(deel.tekst) } }
            }
        }
    }

    if (hernoemen && r != null) NaamDialoog(
        titel = stringResource(R.string.samenvatting_naam_wijzigen), label = stringResource(R.string.naam), begin = r.samenvatting.naam,
        onBevestig = { viewModel.hernoem(it); hernoemen = false }, onAnnuleer = { hernoemen = false },
    )
    if (wissen) BevestigDialoog(
        titel = stringResource(R.string.samenvatting_wissen_titel), tekst = stringResource(R.string.samenvatting_wissen_uitleg),
        knop = stringResource(R.string.verwijderen), onBevestig = { wissen = false; viewModel.verwijder(onTerug) }, onAnnuleer = { wissen = false },
    )
}

/** Ziet eruit als het invoerveld van een gesprek; tik = verder praten met de AI over dit document. */
@Composable
private fun Vraagveld(onClick: () -> Unit) {
    Surface(
        onClick = onClick, shape = MaterialTheme.shapes.extraSmall, color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.heightIn(min = 56.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.samenvatting_vraag), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Icon(painterResource(R.drawable.ic_onderdeel_chat), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

/** Eén regel met voortgang en Stoppen, of (gestopt) een knop om verder te gaan. */
@Composable
internal fun Voortgang(werk: StudieWerk, onStop: () -> Unit, onVerder: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        if (werk.bezig) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Grijs(
                    if (werk.totaal > 0) stringResource(R.string.samenvatting_voortgang, (werk.klaar + 1).coerceAtMost(werk.totaal), werk.totaal) else stringResource(R.string.samenvatting_bezig),
                    Modifier.weight(1f)
                )
                TextButton(onClick = onStop) { Text(stringResource(R.string.chat_stop)) }
            }
            if (werk.totaal > 0) LinearProgressIndicator(progress = { werk.klaar.toFloat() / werk.totaal }, modifier = Modifier.fillMaxWidth())
            else LinearProgressIndicator(Modifier.fillMaxWidth())
        } else {
            if (werk.fout != null) Text(stringResource(R.string.samenvatting_mislukt, werk.fout), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            Button(onClick = onVerder) { Text(stringResource(R.string.samenvatting_verder)) }
        }
    }
}

/** Tekst met punten die netjes inspringen. */
@Composable
private fun Punten(tekst: String) {
    SelectionContainer {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            tekst.lines().filter { it.isNotBlank() }.forEach { regel ->
                val punt = Samenvatplan.isPunt(regel)
                Row {
                    if (punt) Text("•", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(14.dp))
                    Text(Gesprekregels.opmaak(if (punt) regel.trimStart().drop(2) else regel), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
internal fun Grijs(tekst: String, modifier: Modifier = Modifier, maxRegels: Int = Int.MAX_VALUE) {
    Text(tekst, modifier, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = maxRegels, overflow = TextOverflow.Ellipsis)
}

/** "p. 356–360", tik = de pagina openen. */
@Composable
private fun Paginaknop(s: SamenvattingDeel, naar: (Int) -> Unit) {
    Text(
        Bronvraag.paginaLabel(s.paginaVan, s.paginaTot), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.clickable(role = Role.Button) { naar(s.paginaVan) }.padding(vertical = 8.dp)
    )
}

@Composable
internal fun Terugknop(onTerug: () -> Unit) {
    IconButton(onClick = onTerug) { Icon(painterResource(R.drawable.ic_terug), stringResource(R.string.terug)) }
}

/** Pagina's en document; bij losse hoofdstukken geen pagina's, want "p. 14–39" zou dan ook de overgeslagen bladzijden noemen. */
private fun onderregel(r: SamenvattingRegel): String {
    val nummers = (Keuze.lees(r.samenvatting.keuze) as? Keuze.Hoofdstukken)?.nummers
    val aaneen = nummers == null || nummers.last() - nummers.first() == nummers.size - 1
    return if (aaneen) Bronvraag.paginaLabel(r.samenvatting.paginaVan, r.samenvatting.paginaTot) + " · " + r.document else r.document
}

/** Om te delen: kort, en daarna per hoofdstuk. */
private fun alsTekst(r: SamenvattingRegel, kort: SamenvattingDeel?, hoofdstukken: List<SamenvattingDeel>): String = buildString {
    append(r.samenvatting.naam).append('\n').append(onderregel(r))
    if (kort != null) append("\n\n").append(kort.tekst)
    if (kort == null || hoofdstukken.size > 1) hoofdstukken.forEach { h ->
        append("\n\n").append("${h.titel.ifEmpty { Samenvatplan.BEGIN }} (${Bronvraag.paginaLabel(h.paginaVan, h.paginaTot)})").append('\n').append(h.tekst)
    }
}
