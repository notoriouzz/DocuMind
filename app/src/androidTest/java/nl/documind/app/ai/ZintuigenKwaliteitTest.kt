package nl.documind.app.ai

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import nl.documind.app.DocuMindApp
import nl.documind.app.rag.Bronvraag
import nl.documind.app.ui.viewer.IngebouwdeStem
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File

/** Beeld, spraak en vaste vorm: draaien bij een nieuw model of een nieuwe LiteRT-LM (± 1 min, alleen met -e ai 1); uitslag in Logcat. */
@RunWith(AndroidJUnit4::class)
class ZintuigenKwaliteitTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as DocuMindApp
    private val llm = app.container.llmEngine

    @Test
    fun meet() = runBlocking {
        assumeTrue("Alleen met -e ai 1", InstrumentationRegistry.getArguments().getString("ai") == "1")
        assumeTrue("Geen model", llm.laad())
        stap("vorm", "ja|nee") { antwoord("Is Amsterdam de hoofdstad van Nederland?", patroon = "ja|nee") }
        val staven = staafdiagram()
        for ((vraag, goed) in listOf("Welke kleur heeft de hoogste staaf?" to "groen", "Hoeveel staven staan er in de figuur?" to "4", "Welke maand hoort bij de rode staaf?" to "maart"))
            stap("beeld", goed) { antwoord(Bronvraag.paginaBericht(vraag, "Verkoop per maand"), Bronvraag.SYSTEEM_PAGINA, beeld = staven) }
        for (zin in ZINNEN) stap("spraak", zin) { antwoord(Spraak.OPDRACHT, temperatuur = 0.0, geluid = gesproken(zin, "stem.onnx")) }
        for (zin in ENGELSE_ZINNEN) stap("spraak", zin) { antwoord(Spraak.OPDRACHT, temperatuur = 0.0, geluid = gesproken(zin, "stem-en.onnx")) }
    }

    private suspend fun stap(soort: String, goed: String, doe: suspend () -> String) {
        val start = System.currentTimeMillis()
        val uit = runCatching { doe() }.getOrElse { "MISLUKT: $it" }
        Log.i("DocuMindKwaliteit", "[$soort] ${(System.currentTimeMillis() - start) / 1000.0} s, moet zijn: $goed\n    → ${uit.take(300)}")
    }

    private suspend fun antwoord(vraag: String, systeem: String? = null, temperatuur: Double = 0.1, patroon: String? = null, beeld: ByteArray? = null, geluid: ByteArray? = null) =
        llm.antwoord(vraag, systeem = systeem, temperatuur = temperatuur, patroon = patroon, beeld = beeld, geluid = geluid).toList().joinToString("").trim()

    /** Vier gekleurde staven met een maand eronder; groen is het hoogst, rood is maart. */
    private fun staafdiagram(): ByteArray {
        val b = Bitmap.createBitmap(1000, 1000, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }
        val c = Canvas(b)
        val verf = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 44f }
        listOf(Triple("januari", Color.BLUE, 300f), Triple("februari", Color.rgb(0, 150, 0), 750f), Triple("maart", Color.RED, 500f), Triple("april", Color.rgb(255, 150, 0), 200f))
            .forEachIndexed { i, (maand, kleur, hoogte) ->
                val x = 60f + i * 235f
                c.drawRect(x, 880f - hoogte, x + 150f, 880f, verf.apply { color = kleur })
                c.drawText(maand, x, 950f, verf.apply { color = Color.BLACK })
            }
        return ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.JPEG, 90, it) }.toByteArray()
    }

    /** De stem uit de app spreekt de zin in; zo is geen microfoon nodig. */
    private suspend fun gesproken(zin: String, stem: String): ByteArray {
        IngebouwdeStem.maak(app)?.sluit() // zet de stembestanden klaar
        val map = File(app.noBackupFilesDir, "stem")
        val tts = OfflineTts(null, OfflineTtsConfig(model = OfflineTtsModelConfig(vits = OfflineTtsVitsModelConfig(
            model = File(map, stem).path, tokens = File(map, "tokens.txt").path, dataDir = File(map, "espeak-ng-data").path))))
        val uit = tts.generate(zin, 0, 1f)
        tts.release()
        val stap = uit.sampleRate.toDouble() / Spraak.PER_SECONDE
        return Spraak.wav(ShortArray((uit.samples.size / stap).toInt()) { (uit.samples[(it * stap).toInt()] * 32_000).toInt().coerceIn(-32_768, 32_767).toShort() })
    }

    private companion object {
        val ENGELSE_ZINNEN = listOf("How much do I have to pay, and when?", "What are the main points of this document?", "Can I still object to the decision of the council?")
        val ZINNEN = listOf(
            "Wie geeft advies als een bedrijf afvalwater wil lozen in een rivier?",
            "Wat zijn de belangrijkste punten van dit document?",
            "Wanneer moet ik de aanvraag voor de vergunning uiterlijk indienen?",
            "Hoeveel dagen heb ik om bezwaar te maken tegen het besluit van de gemeente?",
        )
    }
}
