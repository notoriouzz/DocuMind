package nl.documind.app.data

import android.content.Context
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import nl.documind.app.data.db.DocuMindDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Importtest op de telefoon met zelfgemaakte PDF's, een tijdelijke database en een tijdelijke opslagmap. */
@RunWith(AndroidJUnit4::class)
class DocumentImporterTest {

    private lateinit var context: Context
    private lateinit var db: DocuMindDatabase
    private lateinit var opslagMap: File
    private lateinit var importer: DocumentImporter
    private lateinit var repo: DocumentRepository

    @Before
    fun opzetten() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, DocuMindDatabase::class.java).build()
        opslagMap = File(context.cacheDir, "test-opslag").apply { deleteRecursively(); mkdirs() }
        val opslag = DocumentOpslag(opslagMap)
        importer = DocumentImporter(context, db.documentDao(), opslag)
        repo = DocumentRepository(db, opslag)
    }

    @After
    fun opruimen() {
        db.close()
        opslagMap.deleteRecursively()
    }

    /** Maakt een echte PDF met [paginas] pagina's in de cache. */
    private fun maakPdf(naam: String, paginas: Int, tekst: String = naam): File {
        val pdf = PdfDocument()
        val paint = Paint().apply { textSize = 24f }
        repeat(paginas) { i ->
            val pagina = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, i + 1).create())
            pagina.canvas.drawText("$tekst – pagina ${i + 1}", 50f, 100f, paint)
            pdf.finishPage(pagina)
        }
        val bestand = File(context.cacheDir, naam)
        bestand.outputStream().use { pdf.writeTo(it) }
        pdf.close()
        return bestand
    }

    @Test
    fun importerenGelukt() = runBlocking {
        val r = importer.importeer(Uri.fromFile(maakPdf("Mijn_Wetboek.pdf", 3)))
        assertTrue(r is ImportResultaat.Gelukt)
        r as ImportResultaat.Gelukt
        assertEquals("Mijn Wetboek", r.titel)
        assertEquals(3, r.aantalPaginas)

        val doc = repo.haalDocument(r.documentId)!!
        assertTrue(repo.bestandVan(doc).exists())
        assertEquals(repo.bestandVan(doc).length(), doc.grootteBytes)
        assertEquals(64, doc.hash.length)
    }

    @Test
    fun zelfdeInhoudAndereNaamIsAlAanwezig() = runBlocking {
        val origineel = maakPdf("a.pdf", 2, tekst = "zelfde")
        val kopie = origineel.copyTo(File(context.cacheDir, "andere naam.pdf"), overwrite = true)
        assertTrue(importer.importeer(Uri.fromFile(origineel)) is ImportResultaat.Gelukt)
        val tweede = importer.importeer(Uri.fromFile(kopie))
        assertTrue(tweede is ImportResultaat.AlAanwezig)
        assertEquals(1, repo.volgDocumenten().first().size)
    }

    @Test
    fun kapotBestandWordtGeweigerd() = runBlocking {
        val kapot = File(context.cacheDir, "kapot.pdf").apply { writeText("dit is geen pdf") }
        val r = importer.importeer(Uri.fromFile(kapot))
        assertEquals(ImportResultaat.Mislukt("kapot.pdf", ImportResultaat.Reden.ONLEESBAAR), r)
        assertTrue(repo.volgDocumenten().first().isEmpty())
        assertTrue(opslagMap.walkTopDown().none { it.isFile }) // ook geen tijdelijk bestand achtergebleven
    }

    @Test
    fun verwijderenHaaltOokBestandWeg() = runBlocking {
        val r = importer.importeer(Uri.fromFile(maakPdf("weg.pdf", 1))) as ImportResultaat.Gelukt
        val bestand = repo.bestandVan(repo.haalDocument(r.documentId)!!)
        repo.verwijderDocument(r.documentId)
        assertFalse(bestand.exists())
        assertTrue(repo.volgDocumenten().first().isEmpty())
    }
}
