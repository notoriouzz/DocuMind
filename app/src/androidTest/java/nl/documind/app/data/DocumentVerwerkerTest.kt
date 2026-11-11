package nl.documind.app.data

import android.content.Context
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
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
        assertEquals(VerwerkStatus.KLAAR.name, doc.verwerkStatus)
        assertEquals(4, doc.verwerktePaginas)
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
