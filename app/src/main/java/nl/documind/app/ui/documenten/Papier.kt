package nl.documind.app.ui.documenten

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.core.content.FileProvider
import nl.documind.app.R
import nl.documind.app.invoer.Papierfoto
import java.io.File

/** Tijdelijke foto's die de camera-app maakt; daar is geen cameratoestemming voor nodig. */
internal object Papier {
    private fun map(context: Context) = File(context.cacheDir, "papier")

    fun nieuweFoto(context: Context): Uri =
        FileProvider.getUriForFile(context, context.packageName + ".bestanden", File(map(context).apply { mkdirs() }, "${System.currentTimeMillis()}.jpg"))

    fun ruimOp(context: Context) { map(context).deleteRecursively() }
}

/**
 * Papier fotograferen: de camera-app maakt de foto, die knip je bij, en dan volgt nog een pagina of het document.
 * @return start de eerste foto.
 */
@Composable
internal fun rememberPapier(onKlaar: (List<Papierfoto>) -> Unit, onGeenCamera: () -> Unit): () -> Unit {
    val context = LocalContext.current
    // Alles bewaard: Android kan de app sluiten terwijl de camera open is
    var fotos by rememberSaveable { mutableStateOf(emptyList<Papierfoto>()) }
    var knippen by rememberSaveable { mutableStateOf<String?>(null) }
    var bezig by rememberSaveable { mutableStateOf<String?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { gelukt ->
        if (gelukt) knippen = bezig
        bezig = null
    }
    fun foto() {
        val uri = Papier.nieuweFoto(context)
        bezig = uri.toString()
        try { camera.launch(uri) } catch (_: ActivityNotFoundException) { bezig = null; onGeenCamera() }
    }
    fun klaar(alle: List<Papierfoto>) { fotos = emptyList(); knippen = null; onKlaar(alle) }
    val nu = knippen
    if (nu != null) Bijknippen(
        nu, onOpnieuw = ::foto,
        onNogEen = { fotos = fotos + Papierfoto(nu, it); knippen = null; foto() },
        onKlaar = { klaar(fotos + Papierfoto(nu, it)) },
        onAnnuleer = { knippen = null; if (fotos.isEmpty()) Papier.ruimOp(context) },
    )
    // Alleen als je de camera of het bijknippen van een volgende pagina afbreekt
    else if (fotos.isNotEmpty() && bezig == null) AlertDialog(
        onDismissRequest = {}, // niet per ongeluk alle foto's kwijtraken
        title = { Text(pluralStringResource(R.plurals.papier_paginas, fotos.size, fotos.size)) },
        text = { Text(stringResource(R.string.papier_uitleg)) },
        confirmButton = { Button(onClick = { klaar(fotos) }) { Text(stringResource(R.string.klaar)) } },
        dismissButton = {
            TextButton(onClick = { fotos = emptyList(); Papier.ruimOp(context) }) { Text(stringResource(R.string.annuleren)) }
            TextButton(onClick = ::foto) { Text(stringResource(R.string.papier_nog_een)) }
        },
    )
    return ::foto
}
