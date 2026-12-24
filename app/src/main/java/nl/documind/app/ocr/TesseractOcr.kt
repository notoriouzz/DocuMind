package nl.documind.app.ocr

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.googlecode.tesseract.android.TessBaseAPI
import nl.documind.app.ai.Taal
import java.io.Closeable
import java.io.File

/**
 * Tekstherkenning (OCR) met Tesseract, volledig offline, in de taal van de pagina.
 * - Begint met Nederlands en Engels samen. Zegt de gelezen tekst duidelijk welke taal het is, dan leest hij verder in die ene taal:
 *   dat gaat sneller en beter. Was het een taal die niet meedeed (Duits), dan leest hij de pagina meteen nog een keer.
 * - De taalbestanden zitten in de app (assets/tessdata) en worden bij het eerste gebruik naar de app-privé map
 *   gekopieerd, want Tesseract kan alleen uit een gewone map lezen.
 * - Niet tegelijk vanuit meerdere threads gebruiken; na afloop [close] aanroepen (geeft geheugen vrij).
 */
class TesseractOcr(private val context: Context) : Closeable {

    private var api: TessBaseAPI? = null

    /** Taalbestanden waarmee nu gelezen wordt. */
    private var talen = BEGIN

    /** Herkent de tekst in [afbeelding]; lege tekst als er niets te lezen is. */
    fun herken(afbeelding: Bitmap): String {
        var (tekst, zeker) = lees(afbeelding)
        val taal = BESTANDEN[Taal.herken(tekst)]
        if (taal != null && taal != talen) {
            val deedMee = taal in talen
            close()
            talen = taal
            if (!deedMee) lees(afbeelding).let { if (it.second > zeker) { tekst = it.first; zeker = it.second } }
        }
        // Een donkere of lege foto geeft losse letters: liever niets dan onzin voorlezen
        return if (zeker < MIN_ZEKER) "" else tekst
    }

    private fun lees(afbeelding: Bitmap): Pair<String, Int> {
        val tess = api ?: start().also { api = it }
        tess.setImage(afbeelding)
        val tekst = tess.utF8Text.orEmpty().trim()
        val zeker = tess.meanConfidence()
        Log.d("DocuMindOcr", "$talen: zekerheid $zeker, ${tekst.length} tekens")
        tess.clear()
        return tekst to zeker
    }

    private fun start(): TessBaseAPI {
        val basis = File(context.noBackupFilesDir, "tesseract")
        talen.split('+').forEach { zorgVoorTaalbestand(basis, it) }
        val tess = TessBaseAPI()
        check(tess.init(basis.absolutePath, talen)) { "Tesseract kon niet starten" }
        // Sauvola: licht en donker per stukje van de pagina bepalen, anders verdwijnt tekst in de schaduw van een foto
        tess.setVariable("thresholding_method", "2")
        return tess
    }

    /** Kopieert het taalbestand (één keer) naar <app>/no_backup/tesseract/tessdata/. */
    private fun zorgVoorTaalbestand(basis: File, taal: String) {
        val doel = File(basis, "tessdata/$taal.traineddata")
        if (doel.exists()) return
        doel.parentFile?.mkdirs()
        val tijdelijk = File(doel.parentFile, "$taal.tmp")
        context.assets.open("tessdata/$taal.traineddata").use { invoer ->
            tijdelijk.outputStream().use { invoer.copyTo(it) }
        }
        check(tijdelijk.renameTo(doel)) { "Taalbestand kon niet worden geplaatst" }
    }

    override fun close() {
        api?.recycle()
        api = null
    }

    private companion object {
        /** 0–100. Gemeten: een foto van een brief 93, een donkere foto zonder tekst 17. */
        const val MIN_ZEKER = 45
        const val BEGIN = "nld+eng"
        /** Taalcode → taalbestand. shortcut: vijf talen; nog een taal is een bestand van 1 tot 5 MB in assets/tessdata en een regel hier. */
        val BESTANDEN = mapOf(Taal.NEDERLANDS to "nld", Taal.ENGELS to "eng", "de" to "deu", "fr" to "fra", "es" to "spa")
    }
}
