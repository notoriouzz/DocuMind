package nl.documind.app.ui.documenten

import android.content.Context
import android.graphics.ImageDecoder
import android.util.Log
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import nl.documind.app.R
import nl.documind.app.invoer.Uitsnede
import java.io.IOException

/** Zo ver naast een hoek of rand mag je hem nog vastpakken; ook de ruimte rond de foto, zodat je niet het terug-gebaar van Android maakt. */
private val Marge = 28.dp

/** Schermvullend: versleep de hoeken of randen om te kiezen welk deel van de foto in het document komt. */
@Composable
internal fun Bijknippen(foto: String, onOpnieuw: () -> Unit, onNogEen: (Uitsnede) -> Unit, onKlaar: (Uitsnede) -> Unit, onAnnuleer: () -> Unit) {
    val context = LocalContext.current
    val beeld by produceState<ImageBitmap?>(null, foto) { value = laad(context, foto) }
    var snede by rememberSaveable(foto) { mutableStateOf(Uitsnede()) }
    // Naast het venster tikken kan niet: het vult het scherm. Terug = annuleren.
    Dialog(onDismissRequest = onAnnuleer, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        // Een venster heeft zijn eigen statusbalk: pictogrammen donker bij het lichte thema
        val venster = (LocalView.current.parent as? DialogWindowProvider)?.window
        val licht = MaterialTheme.colorScheme.surface.luminance() > 0.5f
        SideEffect {
            venster?.let { WindowCompat.getInsetsController(it, it.decorView).run { isAppearanceLightStatusBars = licht; isAppearanceLightNavigationBars = licht } }
        }
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.safeDrawingPadding()) {
                Text(stringResource(R.string.bijknippen), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp))
                Text(
                    stringResource(R.string.bijknippen_uitleg), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    beeld?.let { Kader(it, snede) { s -> snede = s } } ?: CircularProgressIndicator()
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = onAnnuleer) { Text(stringResource(R.string.annuleren)) }
                    TextButton(onClick = onOpnieuw) { Text(stringResource(R.string.foto_opnieuw)) }
                }
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = { onNogEen(snede) }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.papier_nog_een), textAlign = TextAlign.Center) }
                    Button(onClick = { onKlaar(snede) }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.klaar)) }
                }
            }
        }
    }
}

@Composable
private fun Kader(beeld: ImageBitmap, snede: Uitsnede, onSnede: (Uitsnede) -> Unit) {
    val huidig by rememberUpdatedState(snede)
    val kleur = MaterialTheme.colorScheme.primary
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val dichtheid = LocalDensity.current
        val marge = with(dichtheid) { Marge.toPx() }
        val schaal = minOf((constraints.maxWidth - 2 * marge) / beeld.width, (constraints.maxHeight - 2 * marge) / beeld.height).coerceAtLeast(0f)
        val breed = beeld.width * schaal
        val hoog = beeld.height * schaal
        if (breed < 1 || hoog < 1) return@BoxWithConstraints
        // Het aanraakvlak is rondom een marge groter dan de foto
        Box(
            with(dichtheid) { Modifier.size((breed + 2 * marge).toDp(), (hoog + 2 * marge).toDp()) }
                .systemGestureExclusion()
                .pointerInput(breed, hoog) {
                    var greep: Uitsnede.Greep? = null
                    detectDragGestures(onDragStart = { greep = huidig.pak((it.x - marge) / breed, (it.y - marge) / hoog, marge / breed, marge / hoog) }) { stap, weg ->
                        stap.consume()
                        greep?.let { g -> onSnede(huidig.sleep(g, weg.x / breed, weg.y / hoog)) }
                    }
                },
        ) {
            Image(beeld, contentDescription = stringResource(R.string.bijknippen_foto), contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize().padding(Marge))
            Canvas(Modifier.fillMaxSize().padding(Marge)) {
                val l = snede.links * size.width
                val b = snede.boven * size.height
                val r = snede.rechts * size.width
                val o = snede.onder * size.height
                val donker = Color.Black.copy(alpha = 0.6f)
                drawRect(donker, size = Size(size.width, b))
                drawRect(donker, Offset(0f, o), Size(size.width, size.height - o))
                drawRect(donker, Offset(0f, b), Size(l, o - b))
                drawRect(donker, Offset(r, b), Size(size.width - r, o - b))
                drawRect(Color.White, Offset(l, b), Size(r - l, o - b), style = Stroke(2.dp.toPx()))
                for (hoek in listOf(Offset(l, b), Offset(r, b), Offset(l, o), Offset(r, o))) {
                    drawCircle(Color.White, 11.dp.toPx(), hoek)
                    drawCircle(kleur, 8.dp.toPx(), hoek)
                }
            }
        }
    }
}

/** De foto rechtop en klein genoeg voor het scherm; null als hij niet te lezen is (importeren geeft dan de melding). */
private suspend fun laad(context: Context, foto: String): ImageBitmap? = withContext(Dispatchers.IO) {
    try {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, foto.toUri())) { decoder, info, _ ->
            decoder.setTargetSampleSize((maxOf(info.size.width, info.size.height) / 1600).coerceAtLeast(1))
        }.asImageBitmap()
    } catch (e: IOException) {
        Log.w("DocuMindPapier", "Foto niet te lezen", e)
        null
    }
}
