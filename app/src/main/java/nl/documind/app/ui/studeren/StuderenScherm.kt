package nl.documind.app.ui.studeren

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.combine
import nl.documind.app.DocuMindApp
import nl.documind.app.R
import nl.documind.app.study.Kaartjes
import nl.documind.app.study.Samenvatter
import nl.documind.app.ui.InstellingenKnop
import nl.documind.app.ui.Kopje
import nl.documind.app.ui.Regel
import nl.documind.app.ui.RuimteVoorPil
import nl.documind.app.ui.Uitgelicht

/** Aantallen op het tabblad Studeren. [teDoen] kaartjes zijn nu aan de beurt, uit [uitStapels] stapels. */
data class Studiestand(val samenvattingen: Int, val stapels: Int, val teDoen: Int, val uitStapels: Int)

class StuderenViewModel(samenvatter: Samenvatter, kaartjes: Kaartjes) : ViewModel() {
    /** null = nog niet geladen. */
    val stand = inScherm(combine(samenvatter.volgAlle(), kaartjes.volgStapels()) { s, k ->
        Studiestand(s.size, k.size, k.sumOf { it.aanDeBeurt }, k.count { it.aanDeBeurt > 0 })
    }, null)

    companion object {
        val Factory = viewModelFactory {
            initializer { (this[APPLICATION_KEY] as DocuMindApp).container.let { StuderenViewModel(it.samenvatter, it.kaartjes) } }
        }
    }
}

/** Eén plek voor de studiehulpen; bovenaan wat er vandaag te oefenen is. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StuderenScherm(
    onSamenvattingen: () -> Unit, onStapels: () -> Unit, onOefenen: () -> Unit, onInstellingen: () -> Unit,
    viewModel: StuderenViewModel = viewModel(factory = StuderenViewModel.Factory),
) {
    val geladen by viewModel.stand.collectAsStateWithLifecycle()
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(title = { Text(stringResource(R.string.studeren)) }, actions = { InstellingenKnop(onInstellingen) })
        }
    ) { binnen ->
        val stand = geladen ?: return@Scaffold
        Column(Modifier.padding(binnen).fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = RuimteVoorPil + 8.dp)) {
            if (stand.teDoen > 0) Uitgelicht(onClick = onOefenen, knopIcoon = R.drawable.ic_afspelen, knopNaam = stringResource(R.string.oefenen_beginnen), onKnop = onOefenen) {
                Text(pluralStringResource(R.plurals.studeren_te_doen, stand.teDoen, stand.teDoen), style = MaterialTheme.typography.titleLarge)
                Grijs(pluralStringResource(R.plurals.studeren_uit_stapels, stand.uitStapels, stand.uitStapels))
            } else Grijs(stringResource(R.string.studeren_uitleg), Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            Kopje(stringResource(R.string.studeren_onderdelen))
            Regel(
                R.drawable.ic_onderdeel_samenvatting, stringResource(R.string.samenvattingen), stand.samenvattingen,
                pluralStringResource(R.plurals.aantal_samenvattingen, stand.samenvattingen, stand.samenvattingen),
                stringResource(R.string.studeren_samenvatten_uitleg), onSamenvattingen,
            )
            Regel(
                R.drawable.ic_onderdeel_flashcards, stringResource(R.string.oefenen), stand.stapels,
                pluralStringResource(R.plurals.aantal_stapels, stand.stapels, stand.stapels),
                stringResource(R.string.studeren_oefenen_uitleg), onStapels,
            )
        }
    }
}
