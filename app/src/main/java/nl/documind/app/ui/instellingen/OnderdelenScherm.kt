package nl.documind.app.ui.instellingen

import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import nl.documind.app.R

/** Eén gebruikt onderdeel. [tekst] = bestand in assets/licenties met de volledige licentie. */
private class Onderdeel(val naam: String, val waarvoor: String, val licentie: String, val bron: String, val tekst: String)

private const val APACHE = "apache-2.0.txt"

/** Bronvermelding; houd gelijk met docs/LICENTIES.md. */
private val ONDERDELEN = listOf(
    Onderdeel("AndroidX (Jetpack Compose, Material 3, Room, DataStore, WorkManager, Navigation, Lifecycle, Core)", "De basis van de app: schermen, database en achtergrondtaken.", "Apache-2.0 · Google", "https://developer.android.com/jetpack/androidx", APACHE),
    Onderdeel("Kotlin, kotlinx.serialization, coroutines", "De programmeertaal.", "Apache-2.0 · JetBrains", "https://kotlinlang.org", APACHE),
    Onderdeel("Material-pictogrammen", "De pictogrammen in de app.", "Apache-2.0 · Google", "https://fonts.google.com/icons", APACHE),
    Onderdeel("Tesseract4Android, Tesseract", "Herkent de tekst op gescande pagina's, met het Nederlandse taalbestand van tessdata_fast.", "Apache-2.0 · Adaptech, Tesseract-team", "https://github.com/adaptech-cz/Tesseract4Android", APACHE),
    Onderdeel("Leptonica", "Beeldbewerking voor de tekstherkenning.", "BSD-2 · Leptonica", "https://github.com/DanBloomberg/leptonica", "bsd-2-leptonica.txt"),
    Onderdeel("libjpeg", "Leest JPEG-afbeeldingen voor de tekstherkenning. This software is based in part on the work of the Independent JPEG Group.", "IJG · Independent JPEG Group", "https://ijg.org", "libjpeg.txt"),
    Onderdeel("libpng", "Leest PNG-afbeeldingen voor de tekstherkenning.", "PNG Reference Library License 2 · PNG-team", "http://www.libpng.org/pub/png/libpng.html", "libpng.txt"),
    Onderdeel("LiteRT-LM", "Laat het AI-model en het zoekmodel op je telefoon draaien.", "Apache-2.0 · Google AI Edge", "https://github.com/google-ai-edge/LiteRT-LM", APACHE),
    Onderdeel("Gemma 4 E2B, EmbeddingGemma 2", "De AI-modellen. Ze zitten niet in de app; je importeert ze zelf.", "Apache-2.0 · Google", "https://huggingface.co/litert-community", APACHE),
    Onderdeel("sherpa-onnx", "Laat de voorleesstem praten.", "Apache-2.0 · k2-fsa", "https://github.com/k2-fsa/sherpa-onnx", APACHE),
    Onderdeel("ONNX Runtime", "Rekenwerk voor de voorleesstem.", "MIT · Microsoft", "https://github.com/microsoft/onnxruntime", "mit-onnxruntime.txt"),
    Onderdeel("espeak-ng", "Zet tekst om in klanken voor de voorleesstem.", "GPL-3.0 · espeak-ng-team", "https://github.com/espeak-ng/espeak-ng", "gpl-3.0.txt"),
    Onderdeel("Piper-stem nl_NL alex", "De Nederlandse stem.", "CC0 · Rhasspy, OHF-Voice", "https://github.com/OHF-Voice/voice-datasets", "cc0-1.0.txt"),
)

/** Alle gebruikte onderdelen met hun volledige licentie (Instellingen → Over). */
@Composable
fun OnderdelenScherm(onTerug: () -> Unit) {
    UitklapScherm(stringResource(R.string.onderdelen), stringResource(R.string.onderdelen_uitleg), onTerug) {
        items(ONDERDELEN, key = { it.naam }) { o ->
            Uitklapkaart(o.naam) { OnderdeelInhoud(o) }
        }
    }
}

@Composable
private fun OnderdeelInhoud(o: Onderdeel) {
    val context = LocalContext.current
    Text(o.waarvoor, style = MaterialTheme.typography.bodyMedium)
    Text(o.licentie, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    TextButton(onClick = { openLink(context, o.bron) }) { Text(stringResource(R.string.naar_website)) }
    HorizontalDivider()
    val tekst by produceState("", o) {
        value = withContext(Dispatchers.IO) {
            context.assets.open("licenties/${o.tekst}").bufferedReader().use { zonderAfbrekingen(it.readText()) }
        }
    }
    SelectionContainer {
        Text(tekst, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Licentieteksten zijn afgebroken op ± 75 tekens; op een telefoon geeft dat halve regels.
 * Regels binnen een alinea gaan daarom aan elkaar; een lege regel of opsomming blijft een nieuwe regel.
 */
internal fun zonderAfbrekingen(tekst: String): String {
    val nieuweRegel = Regex("""^(?:[*=-]|\(?[0-9a-z]{1,2}[.)]\s|Copyright\b)""")
    return tekst.replace("\r\n", "\n").trim().split(Regex("\n\\s*\n")).joinToString("\n\n") { alinea ->
        alinea.lines().map { it.trim() }.filter { it.isNotEmpty() }
            .fold(StringBuilder()) { uit, regel ->
                if (uit.isNotEmpty()) uit.append(if (nieuweRegel.containsMatchIn(regel)) '\n' else ' ')
                uit.append(regel)
            }.toString()
    }
}
