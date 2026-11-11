package nl.documind.app.data

import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import nl.documind.app.data.db.DocuMindDatabase
import nl.documind.app.data.db.PaginaEntity
import nl.documind.app.data.db.TekstBron
import nl.documind.app.data.db.VerwerkStatus
import kotlin.coroutines.cancellation.CancellationException

/**
 * Leest de tekst van elke pagina van een document en slaat die op in de tabel "paginas".
 * - Hervat: pagina's die al opgeslagen zijn worden overgeslagen.
 * - Slaat op in stukjes van [BLOK] pagina's, zodat afbreken weinig werk kost.
 * - Pagina's zonder tekst krijgen bron LEEG (later OCR, stap 4.3).
 */
class DocumentVerwerker(
    private val db: DocuMindDatabase,
    private val opslag: DocumentOpslag,
) {
    private val documenten = db.documentDao()
    private val paginas = db.paginaDao()

    /**
     * @param voortgang wordt na elk blok aangeroepen met (klaar, totaal).
     * @return true als alle pagina's gelezen zijn.
     */
    suspend fun leesTekst(
        documentId: Long,
        voortgang: suspend (klaar: Int, totaal: Int) -> Unit = { _, _ -> },
    ): Boolean = withContext(Dispatchers.IO) {
        val document = documenten.haal(documentId) ?: return@withContext false
        val start = paginas.laatstePagina(documentId) + 1
        documenten.zetVerwerking(documentId, VerwerkStatus.BEZIG.name, start)
        try {
            ParcelFileDescriptor.open(opslag.bestand(document.bestandspad), ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val totaal = renderer.pageCount
                    val blok = ArrayList<PaginaEntity>(BLOK)
                    for (i in start until totaal) {
                        currentCoroutineContext().ensureActive() // stoppen als de taak wordt afgebroken
                        val tekst = renderer.openPage(i).use { pagina -> tekstVan(pagina) }
                        val bron = if (tekst.isBlank()) TekstBron.LEEG else TekstBron.PDF
                        blok += PaginaEntity(documentId, i, tekst, bron.name)
                        if (blok.size == BLOK || i == totaal - 1) {
                            paginas.bewaar(blok)
                            blok.clear()
                            documenten.zetVerwerking(documentId, VerwerkStatus.BEZIG.name, i + 1)
                            voortgang(i + 1, totaal)
                        }
                    }
                    documenten.zetVerwerking(documentId, VerwerkStatus.KLAAR.name, totaal)
                }
            }
            true
        } catch (e: CancellationException) {
            throw e // afgebroken: status blijft BEZIG, volgende keer verder
        } catch (_: Exception) {
            documenten.zetVerwerking(documentId, VerwerkStatus.FOUT.name, paginas.aantal(documentId))
            false
        }
    }

    companion object {
        const val BLOK = 25

        /** Alle tekst van één pagina, in leesvolgorde van de PDF. */
        fun tekstVan(pagina: PdfRenderer.Page): String =
            pagina.textContents.joinToString("\n") { it.text }.trim()
    }
}
