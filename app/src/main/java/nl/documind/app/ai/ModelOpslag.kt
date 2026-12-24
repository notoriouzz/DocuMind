package nl.documind.app.ai

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import nl.documind.app.R
import java.io.File
import kotlin.coroutines.coroutineContext

/**
 * Het modelbestand (.litertlm) in de app-privé map `no_backup/model/` (niet in back-ups: 2,5 GB).
 * Het model zit nooit in de APK of in Git; de gebruiker importeert het zelf.
 */
class ModelOpslag(private val context: Context, private val naam: String = NAAM) {

    private val map: File get() = File(context.noBackupFilesDir, "model").apply { mkdirs() }

    /** Het geïmporteerde model, of null. */
    val bestand: File? get() = File(map, naam).takeIf { it.isFile && it.length() > 0 }

    /** Grootte van het model in bytes (0 = geen); elk scherm volgt deze ene waarde. */
    private val _grootte = MutableStateFlow(bestand?.length() ?: 0L)
    val grootte: StateFlow<Long> = _grootte.asStateFlow()

    /** Vrije ruimte op de telefoon (bytes). */
    fun vrijeRuimte(): Long = nl.documind.app.data.DocumentOpslag.androidRuimteMeter(context, map)()

    sealed interface Resultaat {
        data object Gelukt : Resultaat
        data class TeWeinigRuimte(val nodig: Long, val vrij: Long) : Resultaat
        data object GeenModel : Resultaat
        data class Fout(val melding: String) : Resultaat
    }

    /**
     * Kopieert het gekozen bestand naar de app. Eerst naar een tijdelijk bestand; pas als alles goed
     * is, wordt het het model (een afgebroken import laat zo nooit een half model achter).
     * [voortgang] krijgt (gekopieerd, totaal) in bytes; totaal kan 0 zijn als Android het niet weet.
     */
    suspend fun importeer(uri: Uri, voortgang: (Long, Long) -> Unit): Resultaat = withContext(Dispatchers.IO) {
        val totaal = context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length.coerceAtLeast(0) } ?: 0L
        val vrij = vrijeRuimte() + (bestand?.length() ?: 0)
        if (totaal > 0 && totaal + MARGE > vrij) return@withContext Resultaat.TeWeinigRuimte(totaal + MARGE, vrij)
        val tijdelijk = File(map, "$naam.deel")
        try {
            context.contentResolver.openInputStream(uri)?.use { invoer ->
                // Een .litertlm begint met de tekst "LITERTLM"; anders is het geen model
                val kop = ByteArray(8)
                val gelezen = invoer.readNBytes(kop, 0, 8)
                if (gelezen < 8 || String(kop, Charsets.US_ASCII) != KOP) return@withContext Resultaat.GeenModel
                tijdelijk.outputStream().use { uit ->
                    uit.write(kop)
                    val buffer = ByteArray(1 shl 20)
                    var klaar = 8L
                    while (true) {
                        coroutineContext.ensureActive()
                        val n = invoer.read(buffer)
                        if (n < 0) break
                        uit.write(buffer, 0, n)
                        klaar += n
                        voortgang(klaar, totaal)
                    }
                }
            } ?: return@withContext Resultaat.Fout(context.getString(R.string.model_reden_openen))
            File(map, naam).delete()
            if (!tijdelijk.renameTo(File(map, naam))) return@withContext Resultaat.Fout(context.getString(R.string.model_reden_opslaan))
            _grootte.value = bestand?.length() ?: 0L
            Resultaat.Gelukt
        } catch (e: Exception) {
            tijdelijk.delete()
            if (e is kotlinx.coroutines.CancellationException) throw e
            Resultaat.Fout(e.message ?: e.javaClass.simpleName)
        }
    }

    fun verwijder() {
        File(map, naam).delete()
        File(map, "$naam.deel").delete()
        _grootte.value = 0L
    }

    companion object {
        const val NAAM = "model.litertlm"
        private const val KOP = "LITERTLM"
        /** Extra ruimte die vrij moet blijven naast het model (500 MB). */
        private const val MARGE = 500L * 1024 * 1024
    }
}
