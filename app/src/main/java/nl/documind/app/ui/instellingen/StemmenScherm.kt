package nl.documind.app.ui.instellingen

import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import nl.documind.app.DocuMindApp
import nl.documind.app.R
import nl.documind.app.ai.Taal
import nl.documind.app.data.StemKeuze
import nl.documind.app.navigation.Stemmen
import nl.documind.app.ui.viewer.GeenVoorleesprogrammaDialoog
import nl.documind.app.ui.viewer.LosVoorlezenKnop
import nl.documind.app.ui.viewer.LosseTekst
import nl.documind.app.ui.viewer.SysteemStem
import nl.documind.app.ui.viewer.TelefoonStem
import nl.documind.app.ui.viewer.VoorleesStatus
import java.util.Locale

/** Talen die de app in een tekst herkent, met een zin om de stem te horen. Altijd in die taal, dus niet in strings.xml. */
private val PROEFZINNEN = linkedMapOf(
    Taal.NEDERLANDS to "Zo klinkt deze stem als ik je documenten voorlees.",
    Taal.ENGELS to "This is how this voice sounds when I read your documents aloud.",
    "de" to "So klingt diese Stimme, wenn ich deine Dokumente vorlese.",
    "fr" to "Voici comment cette voix lit vos documents à haute voix.",
    "es" to "Así suena esta voz cuando leo tus documentos en voz alta.",
    "it" to "Ecco come suona questa voce quando leggo i tuoi documenti.",
    "pt" to "É assim que esta voz soa quando leio os seus documentos.",
    "tr" to "Belgelerini sesli okurken bu ses böyle duyuluyor.",
    "pl" to "Tak brzmi ten głos, gdy czytam twoje dokumenty.",
)

/** Per taal kiezen welke stem voorleest: die van DocuMind, of een stem op de telefoon die zonder internet werkt. */
@Composable
fun StemmenScherm(onTerug: () -> Unit, viewModel: InstellingenViewModel = viewModel(factory = InstellingenViewModel.Factory)) {
    val context = LocalContext.current
    val voorlezer = remember { (context.applicationContext as DocuMindApp).container.voorlezer }
    val status by voorlezer.status.collectAsStateWithLifecycle()
    val gekozen by viewModel.stemmen.collectAsStateWithLifecycle()
    var stemmen by remember { mutableStateOf<Map<String, List<TelefoonStem>>?>(null) }
    val scope = rememberCoroutineScope()
    // Elke keer dat het scherm in beeld komt: misschien is er net een stem geïnstalleerd
    LifecycleResumeEffect(Unit) {
        val taak = scope.launch { stemmen = SysteemStem.alle(context) }
        onPauseOrDispose { taak.cancel() }
    }
    // Een proef hoort bij dit scherm
    DisposableEffect(Unit) { onDispose { if (voorlezer.status.value.los?.proef != null) voorlezer.stop() } }
    if (status.los?.proef != null && status.stand == VoorleesStatus.Stand.GEEN_STEM) GeenVoorleesprogrammaDialoog(geenStem = true, onSluit = voorlezer::stop)

    val taalVanApp = LocalLocale.current.platformLocale
    UitklapScherm(stringResource(R.string.stemmen), stringResource(R.string.stemmen_uitleg), onTerug) {
        PROEFZINNEN.forEach { (taal, zin) ->
            val eigen = taal == Taal.NEDERLANDS || taal == Taal.ENGELS
            val opTelefoon = stemmen?.get(taal).orEmpty()
            if (!eigen && opTelefoon.isEmpty()) return@forEach
            item(key = taal) {
                val keuze = gekozen[taal] ?: StemKeuze(taal)
                Uitklapkaart(Locale.forLanguageTag(taal).getDisplayLanguage(taalVanApp).replaceFirstChar { it.titlecase(taalVanApp) }) {
                    Column(Modifier.selectableGroup()) {
                        Stemregel(
                            stringResource(if (eigen) R.string.stem_documind else R.string.stem_automatisch),
                            stringResource(if (eigen) R.string.stem_documind_uitleg else R.string.stem_automatisch_uitleg),
                            StemKeuze(taal), keuze, zin, viewModel::zetStem,
                        )
                        opTelefoon.forEachIndexed { i, s ->
                            Stemregel(
                                stringResource(R.string.stem_nummer, i + 1),
                                listOf(s.land, stringResource(kwaliteit(s.kwaliteit)), s.programma).filter { it.isNotBlank() }.joinToString(" · "),
                                s.keuze, keuze, zin, viewModel::zetStem,
                            )
                        }
                        // De keuze blijft bewaard; tot de stem terug is, leest de standaardstem
                        if (stemmen != null && keuze.programma.isNotEmpty() && opTelefoon.none { it.keuze == keuze }) Text(
                            stringResource(R.string.stem_weg), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
        item(key = "meer") {
            if (stemmen == null) LinearProgressIndicator(Modifier.fillMaxWidth())
            else OutlinedButton(onClick = { runCatching { context.startActivity(Intent("com.android.settings.TTS_SETTINGS")) } }, Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.stemmen_toevoegen))
            }
        }
    }
}

/** Eén stem: tikken kiest hem, de knop rechts laat hem horen. */
@Composable
private fun Stemregel(naam: String, uitleg: String, stem: StemKeuze, gekozen: StemKeuze, proefzin: String, onKies: (StemKeuze) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).selectable(selected = stem == gekozen, role = Role.RadioButton) { onKies(stem) }.heightIn(min = 56.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = stem == gekozen, onClick = null)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(naam, style = MaterialTheme.typography.bodyLarge)
                Text(uitleg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        LosVoorlezenKnop(LosseTekst(Stemmen, R.string.stemmen, proef = stem), naam) { proefzin }
    }
}

/** Android geeft 100 (zeer laag) tot 500 (zeer goed). */
private fun kwaliteit(k: Int) = when {
    k >= 500 -> R.string.kwaliteit_zeer_goed
    k >= 400 -> R.string.kwaliteit_goed
    k >= 300 -> R.string.kwaliteit_gewoon
    else -> R.string.kwaliteit_laag
}
