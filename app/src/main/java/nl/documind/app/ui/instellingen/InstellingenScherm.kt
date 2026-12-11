package nl.documind.app.ui.instellingen

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import nl.documind.app.R
import nl.documind.app.data.ThemaKeuze

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InstellingenScherm(
    onTerug: () -> Unit,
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

            // ---------- Over ----------
            Sectie(stringResource(R.string.over)) {
                val versie = remember {
                    runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?"
                }
                Waarde(stringResource(R.string.app_name), stringResource(R.string.versie, versie))
                Waarde(stringResource(R.string.maker), stringResource(R.string.maker_naam))
                Waarde(stringResource(R.string.licentie), stringResource(R.string.licentie_waarde))
                Text(
                    stringResource(R.string.over_uitleg),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // ---------- Gebruikte onderdelen (bronvermelding, zelfde lijst als docs/LICENTIES.md) ----------
            Sectie(stringResource(R.string.onderdelen)) {
                Text(
                    stringResource(R.string.onderdelen_uitleg),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ONDERDELEN.forEach { (naam, licentie) -> Waarde(naam, licentie) }
            }
        }
    }
}

/** Naam en licentie; houd gelijk met docs/LICENTIES.md. */
private val ONDERDELEN = listOf(
    "AndroidX, Jetpack Compose, Room, WorkManager" to "Apache-2.0 · Google",
    "Kotlin, kotlinx.serialization, coroutines" to "Apache-2.0 · JetBrains",
    "Material-pictogrammen" to "Apache-2.0 · Google",
    "Tesseract4Android (Tesseract, Leptonica)" to "Apache-2.0, BSD-2 · Adaptech, Tesseract-team",
    "Tesseract Nederlands taalbestand (tessdata_fast)" to "Apache-2.0",
    "LiteRT-LM" to "Apache-2.0 · Google AI Edge",
    "Gemma 4 E2B, EmbeddingGemma 2 (zelf te importeren)" to "Apache-2.0 · Google",
    "sherpa-onnx" to "Apache-2.0 · k2-fsa",
    "ONNX Runtime" to "MIT · Microsoft",
    "espeak-ng (uitspraak)" to "GPL-3.0 · espeak-ng-team",
    "Piper-stem nl_NL alex" to "CC0 · Rhasspy / OHF-Voice",
)

@Composable
private fun Sectie(titel: String, inhoud: @Composable () -> Unit) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(titel, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            inhoud()
        }
    }
}

@Composable
private fun Waarde(label: String, waarde: String) {
    Column(Modifier.padding(vertical = 4.dp)) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Text(waarde, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
