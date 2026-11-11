package nl.documind.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import nl.documind.app.ocr.TesseractOcr
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import nl.documind.app.data.db.DocuMindDatabase
import nl.documind.app.data.db.PaginaEntity
import nl.documind.app.data.db.TekstBron
import nl.documind.app.data.db.VerwerkStatus
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Tekst uitlezen op de telefoon, met een zelfgemaakte PDF (pagina 3 is leeg, zoals een scan). */
@RunWith(AndroidJUnit4::class)
class DocumentVerwerkerTest {

    private lateinit var context: Context
    private lateinit var db: DocuMindDatabase
    private lateinit var opslagMap: File
    private lateinit var importer: DocumentImporter
    private lateinit var verwerker: DocumentVerwerker

    @Before
    fun opzetten() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, DocuMindDatabase::class.java).build()
        opslagMap = File(context.cacheDir, "test-verwerker").apply { deleteRecursively(); mkdirs() }
        val opslag = DocumentOpslag(opslagMap)
        importer = DocumentImporter(context, db.documentDao(), opslag)
        verwerker = DocumentVerwerker(db, opslag)
    }

    @After
    fun opruimen() {
        db.close()
        opslagMap.deleteRecursively()
    }

    /** PDF met [paginas] pagina's; pagina [leeg] (0-based) krijgt geen tekst. */
    private fun maakPdf(paginas: Int, leeg: Int): File {
        val pdf = PdfDocument()
        val paint = Paint().apply { textSize = 20f }
        repeat(paginas) { i ->
            val p = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, i + 1).create())
            if (i != leeg) {
                p.canvas.drawText("Artikel ${i + 1}", 50f, 100f, paint)
                p.canvas.drawText("Dit is de tekst van pagina ${i + 1}.", 50f, 140f, paint)
            }
            pdf.finishPage(p)
        }
        val bestand = File(context.cacheDir, "verwerker-$paginas.pdf")
        bestand.outputStream().use { pdf.writeTo(it) }
        pdf.close()
        return bestand
    }

    private suspend fun importeer(paginas: Int, leeg: Int): Long =
        (importer.importeer(Uri.fromFile(maakPdf(paginas, leeg))) as ImportResultaat.Gelukt).documentId

    @Test
    fun leestTekstPerPaginaEnMarkeertLegePagina() = runBlocking {
        val id = importeer(paginas = 4, leeg = 2)
        assertTrue(verwerker.leesTekst(id))

        val dao = db.paginaDao()
        assertEquals(4, dao.aantal(id))
        val eerste = dao.pagina(id, 0)!!
        assertTrue("tekst was: ${eerste.tekst}", "Artikel 1" in eerste.tekst && "pagina 1" in eerste.tekst)
        assertEquals(TekstBron.PDF.name, eerste.bron)
        assertEquals(listOf(2), dao.legePaginas(id))

        val doc = db.documentDao().haal(id)!!
        assertEquals(VerwerkStatus.OCR.name, doc.verwerkStatus) // lege pagina → eerst OCR
        assertEquals(4, doc.verwerktePaginas)
    }

    @Test
    fun ocrHerkentGescandePagina() = runBlocking {
        val id = (importer.importeer(Uri.fromFile(maakGescandePdf())) as ImportResultaat.Gelukt).documentId
        assertTrue(verwerker.leesTekst(id))
        assertEquals(VerwerkStatus.OCR.name, db.documentDao().haal(id)!!.verwerkStatus)

        TesseractOcr(context).use { ocr ->
            assertTrue(verwerker.herkenLegePaginas(id, herken = ocr::herken))
        }
        val pagina = db.paginaDao().pagina(id, 0)!!
        assertEquals(TekstBron.OCR.name, pagina.bron)
        val tekst = pagina.tekst.lowercase()
        assertTrue("OCR-tekst was: ${pagina.tekst}", "burgerlijk" in tekst && "wetboek" in tekst)
        assertEquals(VerwerkStatus.STRUCTUUR.name, db.documentDao().haal(id)!!.verwerkStatus)
    }

    @Test
    fun bouwStructuurMaaktKoppenEnStukken() = runBlocking {
        val id = importeer(paginas = 4, leeg = -1) // elke pagina begint met "Artikel N"
        assertTrue(verwerker.leesTekst(id))
        assertEquals(VerwerkStatus.STRUCTUUR.name, db.documentDao().haal(id)!!.verwerkStatus)

        assertTrue(verwerker.bouwStructuur(id))
        val koppen = db.structuurDao().volgKoppen(id).first()
        assertEquals(listOf("Artikel 1", "Artikel 2", "Artikel 3", "Artikel 4"), koppen.map { it.titel })
        assertEquals(listOf(0, 1, 2, 3), koppen.map { it.paginaNr })
        val stukken = db.structuurDao().stukken(id)
        assertTrue(stukken.isNotEmpty())
        assertTrue(stukken.joinToString(" ") { it.tekst }.contains("pagina 4"))
        assertEquals(VerwerkStatus.KLAAR.name, db.documentDao().haal(id)!!.verwerkStatus)

        // Nog een keer: vervangt, verdubbelt niet
        assertTrue(verwerker.bouwStructuur(id))
        assertEquals(4, db.structuurDao().volgKoppen(id).first().size)
    }

    /** "Gescande" PDF: de tekst staat alleen als afbeelding op de pagina, er is geen echte tekst. */
    private fun maakGescandePdf(): File {
        val scan = Bitmap.createBitmap(1240, 1754, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }
        val canvas = Canvas(scan)
        val paint = Paint().apply { textSize = 64f; color = Color.BLACK; isAntiAlias = true }
        canvas.drawText("Burgerlijk Wetboek", 100f, 300f, paint)
        canvas.drawText("Artikel 1 Personenrecht", 100f, 420f, paint)
        val pdf = PdfDocument()
        val p = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        p.canvas.drawBitmap(scan, null, Rect(0, 0, 595, 842), null)
        pdf.finishPage(p)
        val bestand = File(context.cacheDir, "gescand.pdf")
        bestand.outputStream().use { pdf.writeTo(it) }
        pdf.close()
        scan.recycle()
        return bestand
    }

    @Test
    fun hervatNaAfbreken() = runBlocking {
        val id = importeer(paginas = 60, leeg = -1)
        // Alsof de eerste 30 pagina's al gelezen waren
        db.paginaDao().bewaar((0 until 30).map { PaginaEntity(id, it, "al gelezen", TekstBron.PDF.name) })

        val stappen = mutableListOf<Int>()
        assertTrue(verwerker.leesTekst(id) { klaar, _ -> stappen += klaar })

        assertEquals("al gelezen", db.paginaDao().pagina(id, 0)!!.tekst) // niet opnieuw gelezen
        assertTrue("Artikel 31" in db.paginaDao().pagina(id, 30)!!.tekst)
        assertEquals(60, db.paginaDao().aantal(id))
        assertEquals(listOf(55, 60), stappen) // blokken van 25 vanaf pagina 31
    }
}
