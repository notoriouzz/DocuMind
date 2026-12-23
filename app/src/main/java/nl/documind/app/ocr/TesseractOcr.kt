package nl.documind.app.ocr

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.googlecode.tesseract.android.TessBaseAPI
import java.io.Closeable
import java.io.File

/**
 * Tekstherkenning (OCR) met Tesseract, volledig offline, Nederlands.
 * - Het taalbestand zit in de app (assets/tessdata/nld.traineddata) en wordt bij het eerste gebruik
 *   naar de app-privé map gekopieerd, want Tesseract kan alleen uit een gewone map lezen.
 * - Niet tegelijk vanuit meerdere threads gebruiken; na afloop [close] aanroepen (geeft geheugen vrij).
 */
class TesseractOcr(private val context: Context) : Closeable {

    private var api: TessBaseAPI? = null

    /** Herkent de tekst in [afbeelding]; lege tekst als er niets te lezen is. */
    fun herken(afbeelding: Bitmap): String {
        val tess = api ?: start().also { api = it }
        tess.setImage(afbeelding)
        val tekst = tess.utF8Text.orEmpty()
        val zeker = tess.meanConfidence()
        Log.d("DocuMindOcr", "Zekerheid $zeker, ${tekst.length} tekens")
        tess.clear()
        // Een donkere of lege foto geeft losse letters: liever niets dan onzin voorlezen
        if (zeker < MIN_ZEKER) return ""
        return tekst.trim()
    }

    private fun start(): TessBaseAPI {
        val basis = zorgVoorTaalbestand()
        val tess = TessBaseAPI()
        check(tess.init(basis.absolutePath, TAAL)) { "Tesseract kon niet starten" }
        // Sauvola: licht en donker per stukje van de pagina bepalen, anders verdwijnt tekst in de schaduw van een foto
        tess.setVariable("thresholding_method", "2")
        return tess
    }

    /** Kopieert het taalbestand (één keer) naar <app>/no_backup/tesseract/tessdata/. */
    private fun zorgVoorTaalbestand(): File {
        val basis = File(context.noBackupFilesDir, "tesseract")
        val doel = File(basis, "tessdata/$TAAL.traineddata")
        if (!doel.exists()) {
            doel.parentFile?.mkdirs()
            val tijdelijk = File(doel.parentFile, "$TAAL.tmp")
            context.assets.open("tessdata/$TAAL.traineddata").use { invoer ->
                tijdelijk.outputStream().use { invoer.copyTo(it) }
            }
            check(tijdelijk.renameTo(doel)) { "Taalbestand kon niet worden geplaatst" }
        }
        return basis
    }

    override fun close() {
        api?.recycle()
        api = null
    }

    private companion object {
        /** 0–100. Gemeten: een foto van een brief 93, een donkere foto zonder tekst 17. */
        const val MIN_ZEKER = 45
        const val TAAL = "nld"
    }
}
