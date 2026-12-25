package nl.documind.app.data

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import androidx.core.graphics.createBitmap
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import androidx.room.withTransaction
import nl.documind.app.data.db.DocuMindDatabase
import nl.documind.app.data.db.KopEntity
import nl.documind.app.data.db.PaginaEntity
import nl.documind.app.data.db.StukEntity
import nl.documind.app.data.db.StukVectorEntity
import nl.documind.app.ai.ZoekModel
import nl.documind.app.rag.Vectoren
import nl.documind.app.rag.StructuurBouwer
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
    private val structuur = db.structuurDao()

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
                    // Pagina's zonder tekst? Dan volgt OCR (zie [herkenLegePaginas]).
                    val volgende = if (paginas.legePaginas(documentId).isEmpty()) VerwerkStatus.STRUCTUUR else VerwerkStatus.OCR
                    documenten.zetVerwerking(documentId, volgende.name, totaal)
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

    /**
     * OCR voor de pagina's zonder tekst (gescand). Per pagina: scherp tekenen (± 300 dpi) → [herken] → opslaan.
     * Hervat vanzelf: alleen pagina's met bron LEEG worden gedaan. Vindt OCR niets, dan wordt de pagina
     * als OCR met lege tekst bewaard, zodat hij niet steeds opnieuw geprobeerd wordt.
     *
     * Stopt na een pagina als [ietsAnders] voorgaat; de status blijft dan OCR.
     *
     * @param herken de OCR-motor (in de app [nl.documind.app.ocr.TesseractOcr]); in tests te vervangen.
     */
    suspend fun herkenLegePaginas(
        documentId: Long,
        herken: (Bitmap) -> String,
        ietsAnders: suspend () -> Boolean = { false },
        voortgang: suspend (klaar: Int, totaal: Int) -> Unit = { _, _ -> },
    ): Boolean = withContext(Dispatchers.IO) {
        val document = documenten.haal(documentId) ?: return@withContext false
        val leeg = paginas.legePaginas(documentId)
        try {
            if (leeg.isNotEmpty()) {
                ParcelFileDescriptor.open(opslag.bestand(document.bestandspad), ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        leeg.forEachIndexed { n, nr ->
                            currentCoroutineContext().ensureActive()
                            val afbeelding = renderer.openPage(nr).use { tekenVoorOcr(it) }
                            val tekst = try { herken(afbeelding) } finally { afbeelding.recycle() }
                            paginas.bewaar(listOf(PaginaEntity(documentId, nr, tekst, TekstBron.OCR.name)))
                            voortgang(n + 1, leeg.size)
                            if (n + 1 < leeg.size && ietsAnders()) return@withContext false
                        }
                    }
                }
            }
            documenten.zetVerwerking(documentId, VerwerkStatus.STRUCTUUR.name, document.aantalPaginas)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            documenten.zetVerwerking(documentId, VerwerkStatus.FOUT.name, paginas.aantal(documentId))
            false
        }
    }

    /**
     * Laatste stap: inhoudsopgave (koppen) en tekststukken voor de AI maken uit de opgeslagen paginatekst.
     * Leest de pagina's in porties van [BLOK] en vervangt eerdere koppen/stukken van dit document.
     */
    suspend fun bouwStructuur(documentId: Long): Boolean = withContext(Dispatchers.IO) {
        val document = documenten.haal(documentId) ?: return@withContext false
        try {
            val bouwer = StructuurBouwer(opslag.leesKoppen(document.bestandspad))
            var vanaf = 0
            while (true) {
                currentCoroutineContext().ensureActive()
                val portie = structuur.paginas(documentId, vanaf, BLOK * 4)
                if (portie.isEmpty()) break
                portie.forEach { bouwer.voegPaginaToe(it.paginaNr, it.tekst) }
                vanaf = portie.last().paginaNr + 1
            }
            val (koppen, stukken) = bouwer.resultaat()
            db.withTransaction {
                structuur.wisKoppen(documentId)
                structuur.wisStukken(documentId)
                structuur.voegKoppenToe(koppen.mapIndexed { i, k -> KopEntity(documentId = documentId, volgorde = i, niveau = k.niveau, titel = k.titel, paginaNr = k.paginaNr) })
                structuur.voegStukkenToe(stukken.mapIndexed { i, s -> StukEntity(documentId = documentId, volgorde = i, paginaVan = s.paginaVan, paginaTot = s.paginaTot, context = s.context, tekst = s.tekst) })
                documenten.zetVerwerking(documentId, VerwerkStatus.KLAAR.name, document.aantalPaginas)
            }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            documenten.zetVerwerking(documentId, VerwerkStatus.FOUT.name, paginas.aantal(documentId))
            false
        }
    }

    /** Hoeveel stukken nog geen betekenis-vector hebben. */
    suspend fun aantalZonderVector(): Int = db.vectorDao().aantalZonderVector()

    /**
     * Zoeken op betekenis (5.7): vectoren maken voor alle stukken die er nog geen hebben, in porties van [VECTOR_BLOK].
     * Stopt als het zoekmodel niet werkt; afgebroken = later verder waar het was (alleen stukken zonder vector).
     * Stopt ook na een portie als [ietsAnders] voorgaat.
     * @return true = gestopt voor [ietsAnders].
     */
    suspend fun maakVectoren(zoekModel: ZoekModel, ietsAnders: suspend () -> Boolean = { false }, voortgang: suspend (Int, Int) -> Unit) = withContext(Dispatchers.IO) {
        val dao = db.vectorDao()
        val totaal = dao.aantalZonderVector()
        var klaar = 0
        val start = System.currentTimeMillis()
        var onderbroken = false
        while (true) {
            currentCoroutineContext().ensureActive()
            onderbroken = ietsAnders()
            if (onderbroken) break
            val stukken = dao.zonderVector(VECTOR_BLOK)
            if (stukken.isEmpty()) break
            val vectoren = zoekModel.vectoren(stukken.map { ZoekModel.stukTekst(it.context, it.tekst) }) ?: break
            // Stuk net verwijderd (document weg of opnieuw ingedeeld)? Dan faalt de koppeling: deze portie overslaan
            val gelukt = runCatching { dao.voegToe(stukken.zip(vectoren) { s, v -> StukVectorEntity(s.id, Vectoren.naarBytes(v)) }) }.isSuccess
            if (!gelukt && dao.zonderVector(VECTOR_BLOK).map { it.id } == stukken.map { it.id }) break // blijft mislukken: stoppen
            klaar += stukken.size
            voortgang(klaar.coerceAtMost(totaal), totaal)
        }
        android.util.Log.i("DocuMindRAG", "Vectoren: $klaar stukken in ${System.currentTimeMillis() - start} ms" + if (onderbroken) ", eerst een nieuw document" else "")
        onderbroken
    }

    companion object {
        /** Stukken per keer door het zoekmodel. Klein, want een zoekopdracht wacht tot de portie klaar is (± 0,6 s per stuk). */
        const val VECTOR_BLOK = 4
        const val BLOK = 25

        /** Resolutie voor OCR: 300 dpi is de gangbare maat voor Tesseract; hoogstens 3000 px breed. */
        private const val OCR_DPI = 300
        private const val OCR_MAX_BREEDTE = 3000

        /** Pagina als scherpe afbeelding met witte achtergrond (PDF-punten zijn 1/72 inch). */
        fun tekenVoorOcr(pagina: PdfRenderer.Page): Bitmap {
            val breedte = (pagina.width * OCR_DPI / 72).coerceIn(1, OCR_MAX_BREEDTE)
            val hoogte = (breedte.toLong() * pagina.height / pagina.width).toInt().coerceAtLeast(1)
            return createBitmap(breedte, hoogte).also {
                it.eraseColor(Color.WHITE)
                pagina.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
            }
        }

        /** Alle tekst van één pagina, in leesvolgorde van de PDF. */
        fun tekstVan(pagina: PdfRenderer.Page): String =
            pagina.textContents.joinToString("\n") { it.text }.trim()
    }
}
