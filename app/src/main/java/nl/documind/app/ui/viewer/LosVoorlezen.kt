package nl.documind.app.ui.viewer

import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import nl.documind.app.DocuMindApp
import nl.documind.app.R

// Voorlezen van tekst die geen document is: een samenvatting, een antwoord van de AI, een woord uit de uitspraaklijst.

/** Leest [tekst] voor, of pauzeert en hervat als dat al bezig is. */
@Composable
fun LosVoorlezenKnop(los: LosseTekst, titel: String, modifier: Modifier = Modifier, enabled: Boolean = true, tekst: () -> String) {
    val context = LocalContext.current
    val voorlezer = remember { (context.applicationContext as DocuMindApp).container.voorlezer }
    val stand by remember(los) { voorlezer.status.map { if (it.los == los) it.stand else VoorleesStatus.Stand.UIT }.distinctUntilChanged() }
        .collectAsStateWithLifecycle(VoorleesStatus.Stand.UIT)
    val speelt = stand == VoorleesStatus.Stand.STARTEN || stand == VoorleesStatus.Stand.LEZEN
    IconButton(
        onClick = {
            when {
                speelt -> voorlezer.pauzeer()
                stand == VoorleesStatus.Stand.GEPAUZEERD -> { voorlezer.hervat(); VoorleesService.start(context) }
                else -> { voorlezer.startTekst(titel, tekst(), los); VoorleesService.start(context) }
            }
        },
        enabled = enabled, modifier = modifier,
    ) { Icon(painterResource(if (speelt) R.drawable.ic_pauze else R.drawable.ic_luisteren), stringResource(if (speelt) R.string.pauzeren else R.string.voorlezen)) }
}

/** Onderin het scherm waar de tekst staat: wat er voorgelezen wordt, met pauze en stoppen. */
@Composable
fun LosVoorlezenBalk(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val voorlezer = remember { (context.applicationContext as DocuMindApp).container.voorlezer }
    val status by remember { voorlezer.status.map { it.copy(zin = "", zinNr = -1, woord = -1) }.distinctUntilChanged() }.collectAsStateWithLifecycle(VoorleesStatus())
    if (status.los != null && (status.stand == VoorleesStatus.Stand.GEEN_PROGRAMMA || status.stand == VoorleesStatus.Stand.GEEN_STEM)) {
        GeenVoorleesprogrammaDialoog(geenStem = status.stand == VoorleesStatus.Stand.GEEN_STEM, onSluit = voorlezer::stop)
    }
    if (status.bezig && status.los != null) VoorleesMini(
        status, onOpen = null, onAfspelen = { voorlezer.hervat(); VoorleesService.start(context) }, onPauze = voorlezer::pauzeer, onStop = voorlezer::stop, modifier = modifier,
    )
}
