package nl.documind.app.ui.instellingen

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.text.format.Formatter
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import nl.documind.app.R
import nl.documind.app.data.ThemaKeuze

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InstellingenScherm(
    onTerug: () -> Unit,
    onHandleiding: () -> Unit,
    onOnderdelen: () -> Unit,
    viewModel: InstellingenViewModel = viewModel(factory = InstellingenViewModel.Factory),
) {
    val instellingen by viewModel.huidig.collectAsStateWithLifecycle()
    val opslag by viewModel.opslag.collectAsStateWithLifecycle()
    val bezigMetWissen by viewModel.bezigMetWissen.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Opslag opnieuw meten als het scherm weer zichtbaar wordt
    LifecycleResumeEffect(Unit) {
        viewModel.ververs()
        onPauseOrDispose { }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.instellingen)) },
                navigationIcon = {
                    IconButton(onClick = onTerug) {
                        Icon(painterResource(R.drawable.ic_terug), contentDescription = stringResource(R.string.terug))
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            Modifier.padding(innerPadding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ---------- AI-model ----------
            Sectie(stringResource(R.string.ai_model)) {
                AiModelBlok()
            }
            Sectie(stringResource(R.string.zoekmodel)) {
                ZoekModelBlok()
            }

            // ---------- Weergave ----------
            Sectie(stringResource(R.string.weergave)) {
                Text(stringResource(R.string.thema), style = MaterialTheme.typography.titleSmall)
                Column(Modifier.selectableGroup()) {
                    listOf(
                        ThemaKeuze.SYSTEEM to R.string.thema_systeem,
                        ThemaKeuze.LICHT to R.string.thema_licht,
                        ThemaKeuze.DONKER to R.string.thema_donker,
                    ).forEach { (keuze, tekst) ->
                        val gekozen = instellingen?.thema == keuze
                        Row(
                            Modifier.fillMaxWidth()
                                .selectable(selected = gekozen, onClick = { viewModel.zetThema(keuze) }, role = Role.RadioButton)
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = gekozen, onClick = null)
                            Spacer(Modifier.width(12.dp))
                            Text(stringResource(tekst), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
                val dynamisch = instellingen?.dynamischeKleuren == true
                Row(
                    Modifier.fillMaxWidth()
                        .toggleable(value = dynamisch, onValueChange = viewModel::zetDynamischeKleuren, role = Role.Switch)
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.dynamische_kleuren), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            stringResource(R.string.dynamische_kleuren_uitleg),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = dynamisch, onCheckedChange = null)
                }
            }

            // ---------- Opslag ----------
            Sectie(stringResource(R.string.opslag)) {
                val o = opslag
                if (o != null) {
                    Waarde(
                        stringResource(R.string.documenten),
                        pluralStringResource(R.plurals.aantal_documenten, o.aantalDocumenten, o.aantalDocumenten) +
                            " · " + Formatter.formatShortFileSize(context, o.documentenBytes)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Waarde(stringResource(R.string.miniaturen), Formatter.formatShortFileSize(context, o.miniaturenBytes))
                        }
                        TextButton(onClick = viewModel::wisMiniaturen, enabled = !bezigMetWissen && o.miniaturenBytes > 0) {
                            Text(stringResource(R.string.wissen))
                        }
                    }
                    Text(
                        stringResource(R.string.miniaturen_uitleg),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // ---------- Hulp, steun, over ----------
            Sectie(stringResource(R.string.hulp), rijen = true) {
                TikRij(stringResource(R.string.handleiding), stringResource(R.string.handleiding_uitleg), R.drawable.ic_handleiding, onHandleiding)
            }
            Sectie(stringResource(R.string.steun), rijen = true) {
                TikRij(stringResource(R.string.koffie), stringResource(R.string.koffie_uitleg), R.drawable.ic_koffie) { openLink(context, KOFI) }
            }
            Sectie(stringResource(R.string.over), rijen = true) {
                val versie = remember {
                    runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?"
                }
                Rij(stringResource(R.string.app_name), stringResource(R.string.versie, versie)) {
                    Image(painterResource(R.drawable.logo_documind), contentDescription = null, Modifier.size(40.dp))
                }
                HorizontalDivider()
                Rij(stringResource(R.string.maker), uitleg = null) { Text(stringResource(R.string.maker_naam), style = MaterialTheme.typography.titleMedium) }
                HorizontalDivider()
                TikRij(stringResource(R.string.broncode), stringResource(R.string.broncode_uitleg)) { openLink(context, BRONCODE) }
                HorizontalDivider()
                TikRij(stringResource(R.string.onderdelen), stringResource(R.string.onderdelen_rij_uitleg), onClick = onOnderdelen)
            }
            Text(
                stringResource(R.string.copyright),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private const val KOFI = "https://ko-fi.com/tartaruzz"
private const val BRONCODE = "https://github.com/notoriouzz/DocuMind"

/** Opent een webpagina in de browser (de app zelf heeft geen internet nodig). */
internal fun openLink(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, R.string.geen_browser, Toast.LENGTH_LONG).show()
    }
}

/** Kop boven een kaart. [rijen] = de inhoud bestaat uit rijen die tot de rand van de kaart lopen. */
@Composable
private fun Sectie(titel: String, rijen: Boolean = false, inhoud: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            titel.uppercase(), style = MaterialTheme.typography.labelLarge, letterSpacing = 1.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 8.dp).semantics { heading() }
        )
        ElevatedCard(Modifier.fillMaxWidth()) {
            if (rijen) inhoud()
            else Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { inhoud() }
        }
    }
}

/** Tikbare rij met pijltje; [icoon] is optioneel. */
@Composable
private fun TikRij(titel: String, uitleg: String, @DrawableRes icoon: Int? = null, onClick: () -> Unit) {
    Rij(titel, uitleg, Modifier.clickable(role = Role.Button, onClick = onClick), icoon) {
        Icon(painterResource(R.drawable.ic_verder), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Rij(titel: String, uitleg: String?, modifier: Modifier = Modifier, @DrawableRes icoon: Int? = null, rechts: @Composable () -> Unit) {
    Row(modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icoon != null) {
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center
            ) { Icon(painterResource(icoon), contentDescription = null, Modifier.size(22.dp)) }
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(titel, style = MaterialTheme.typography.titleMedium)
            if (uitleg != null) Text(uitleg, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        rechts()
    }
}

@Composable
private fun Waarde(label: String, waarde: String) {
    Column(Modifier.padding(vertical = 4.dp)) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Text(waarde, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
