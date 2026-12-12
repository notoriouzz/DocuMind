package nl.documind.app.data

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import nl.documind.app.data.db.DocumentDao
import nl.documind.app.data.db.DocumentEntity
import nl.documind.app.invoer.BeveiligdException
import nl.documind.app.invoer.Bestandslezer
import nl.documind.app.invoer.PdfMaker
import nl.documind.app.pdf.PdfInfo
import nl.documind.app.rag.Kop
import java.io.File
import java.io.IOException
import java.security.DigestInputStream
import java.security.MessageDigest
import kotlin.coroutines.cancellation.CancellationException

/** Uitkomst van het importeren van één bestand. */
sealed interface ImportResultaat {
    data class Gelukt(val documentId: Long, val titel: String, val aantalPaginas: Int) : ImportResultaat
    /** Precies hetzelfde bestand staat er al (zelfde inhoud, ook als de naam anders is). */
    data class AlAanwezig(val bestaandeTitel: String) : ImportResultaat
    data class Mislukt(val naam: String, val reden: Reden) : ImportResultaat

    enum class Reden { BEVEILIGD, ONLEESBAAR, GEEN_RUIMTE, NIET_TE_OPENEN }
}

/**
 * Importeert documenten die de gebruiker kiest met de Android-bestandskiezer. Een Word- of ander tekstbestand wordt hier een PDF,
 * zodat de rest van de app (bladeren, zoeken, bronnen met paginanummers) er vanzelf mee werkt.
 * Stappen: kopiëren naar een tijdelijk bestand (en tegelijk de SHA-256 berekenen) →
 * dubbele controleren → zo nodig omzetten → PDF controleren → naar de app-privé map verplaatsen → in de database zetten.
 */
class DocumentImporter(
    private val context: Context,
    private val dao: DocumentDao,
    private val opslag: DocumentOpslag,
) {

    suspend fun importeer(uri: Uri): ImportResultaat = withContext(Dispatchers.IO) { doeImport(uri) }

    private suspend fun doeImport(uri: Uri): ImportResultaat {
        val (naam, opgegevenGrootte) = leesNaamEnGrootte(uri)
        if (opgegevenGrootte != null && opslag.vrijeRuimte() < opgegevenGrootte + DocumentOpslag.RESERVE_BYTES) {
            return ImportResultaat.Mislukt(naam, ImportResultaat.Reden.GEEN_RUIMTE)
        }

        val gekozen = opslag.nieuwTijdelijkBestand()
        var omgezet: File? = null
        try {
            // 1. Kopiëren en tegelijk de vingerafdruk (SHA-256) berekenen
            val digest = MessageDigest.getInstance("SHA-256")
            val invoer = context.contentResolver.openInputStream(uri)
                ?: return ImportResultaat.Mislukt(naam, ImportResultaat.Reden.NIET_TE_OPENEN)
            invoer.use { DigestInputStream(it, digest).use { d -> gekozen.outputStream().use { uit -> d.copyTo(uit) } } }
            val hash = digest.digest().joinToString("") { "%02x".format(it) }

            // 2. Staat dit bestand er al?
            dao.zoekOpHash(hash)?.let { return ImportResultaat.AlAanwezig(it.titel) }

            // 3. Geen PDF? Dan maken we er een van
            var tijdelijk = gekozen
            var koppen = emptyList<Kop>()
            if (!Bestandslezer.isPdf(gekozen, naam)) {
                tijdelijk = opslag.nieuwTijdelijkBestand().also { omgezet = it }
                try {
                    koppen = PdfMaker.maak(Bestandslezer.lees(gekozen, naam), tijdelijk)
                } catch (_: BeveiligdException) {
                    return ImportResultaat.Mislukt(naam, ImportResultaat.Reden.BEVEILIGD)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) { // een kapot bestand kan overal in het lezen misgaan
                    Log.w(TAG, "Omzetten mislukt", e)
                    return ImportResultaat.Mislukt(naam, ImportResultaat.Reden.ONLEESBAAR)
                } catch (e: OutOfMemoryError) {
                    Log.w(TAG, "Te groot om om te zetten", e)
                    return ImportResultaat.Mislukt(naam, ImportResultaat.Reden.ONLEESBAAR)
                }
            }
            val grootte = tijdelijk.length()

            // 4. Is het een bruikbare PDF?
            val paginas = when (val info = PdfInfo.lees(tijdelijk)) {
                is PdfInfo.Resultaat.Ok -> info.aantalPaginas
                PdfInfo.Resultaat.Beveiligd -> return ImportResultaat.Mislukt(naam, ImportResultaat.Reden.BEVEILIGD)
                PdfInfo.Resultaat.Onleesbaar -> return ImportResultaat.Mislukt(naam, ImportResultaat.Reden.ONLEESBAAR)
            }

            // 5. Naar de vaste plek verplaatsen
            if (opslag.vrijeRuimte() < grootte + DocumentOpslag.RESERVE_BYTES) {
                return ImportResultaat.Mislukt(naam, ImportResultaat.Reden.GEEN_RUIMTE)
            }
            val pad = opslag.padVoor(hash)
            val doel = opslag.bestand(pad)
            doel.parentFile?.mkdirs()
            if (!tijdelijk.renameTo(doel)) tijdelijk.copyTo(doel, overwrite = true)
            if (koppen.isNotEmpty()) opslag.bewaarKoppen(pad, koppen)

            // 6. In de database
            val titel = titelUit(naam)
            val id = try {
                dao.voegToe(
                    DocumentEntity(
                        titel = titel, oorspronkelijkeNaam = naam, bestandspad = pad, hash = hash,
                        grootteBytes = grootte, aantalPaginas = paginas, toegevoegdOp = System.currentTimeMillis(),
                    )
                )
            } catch (_: SQLiteConstraintException) {
                // Tegelijk al door een andere import toegevoegd
                return ImportResultaat.AlAanwezig(titel)
            }
            return ImportResultaat.Gelukt(id, titel, paginas)
        } catch (_: IOException) {
            return ImportResultaat.Mislukt(naam, ImportResultaat.Reden.NIET_TE_OPENEN)
        } catch (_: SecurityException) {
            return ImportResultaat.Mislukt(naam, ImportResultaat.Reden.NIET_TE_OPENEN)
        } finally {
            gekozen.delete()
            omgezet?.delete()
        }
    }

    /** Bestandsnaam en grootte zoals de bestandskiezer ze doorgeeft (kan ontbreken). */
    private fun leesNaamEnGrootte(uri: Uri): Pair<String, Long?> {
        var naam: String? = null
        var grootte: Long? = null
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { c ->
                    if (c.moveToFirst()) {
                        val n = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val g = c.getColumnIndex(OpenableColumns.SIZE)
                        if (n >= 0 && !c.isNull(n)) naam = c.getString(n)
                        if (g >= 0 && !c.isNull(g)) grootte = c.getLong(g)
                    }
                }
        }
        return (naam ?: uri.lastPathSegment ?: "Document.pdf") to grootte
    }

    companion object {
        private const val TAG = "DocuMindImport"

        /** "Burgerlijk_Wetboek.pdf" → "Burgerlijk Wetboek". */
        fun titelUit(bestandsnaam: String): String =
            bestandsnaam.substringAfterLast('/')
                .replace(Bestandslezer.ACHTERVOEGSEL, "")
                .replace('_', ' ')
                .trim()
                .ifEmpty { "Document" }
    }
}
