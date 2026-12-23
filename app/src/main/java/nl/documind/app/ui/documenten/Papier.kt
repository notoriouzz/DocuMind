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
import androidx.core.net.toUri
import nl.documind.app.R
import java.io.File

/** Tijdelijke foto's die de camera-app maakt; daar is geen cameratoestemming voor nodig. */
internal object Papier {
    private fun map(context: Context) = File(context.cacheDir, "papier")

    fun nieuweFoto(context: Context): Uri =
        FileProvider.getUriForFile(context, context.packageName + ".bestanden", File(map(context).apply { mkdirs() }, "${System.currentTimeMillis()}.jpg"))

    fun ruimOp(context: Context) { map(context).deleteRecursively() }
}

/**
 * Papier fotograferen: de camera-app maakt de foto, daarna kies je nog een pagina of klaar.
 * @return start de eerste foto.
 */
@Composable
internal fun rememberPapier(onKlaar: (List<Uri>) -> Unit, onGeenCamera: () -> Unit): () -> Unit {
    val context = LocalContext.current
    // Bewaard als tekst: Android kan de app sluiten terwijl de camera open is
    var fotos by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var bezig by rememberSaveable { mutableStateOf<String?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { gelukt ->
        if (gelukt) bezig?.let { fotos = fotos + it }
        bezig = null
    }
    fun foto() {
        val uri = Papier.nieuweFoto(context)
        bezig = uri.toString()
        try { camera.launch(uri) } catch (_: ActivityNotFoundException) { bezig = null; onGeenCamera() }
    }
    if (fotos.isNotEmpty() && bezig == null) AlertDialog(
        onDismissRequest = {}, // niet per ongeluk alle foto's kwijtraken
        title = { Text(pluralStringResource(R.plurals.papier_paginas, fotos.size, fotos.size)) },
        text = { Text(stringResource(R.string.papier_uitleg)) },
        confirmButton = { Button(onClick = { onKlaar(fotos.map { it.toUri() }); fotos = emptyList() }) { Text(stringResource(R.string.klaar)) } },
        dismissButton = {
            TextButton(onClick = { fotos = emptyList(); Papier.ruimOp(context) }) { Text(stringResource(R.string.annuleren)) }
            TextButton(onClick = ::foto) { Text(stringResource(R.string.papier_nog_een)) }
        },
    )
    return ::foto
}
