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
import nl.documind.app.invoer.Papierfoto
import nl.documind.app.invoer.Uitsnede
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

    /** Een foto van papier wordt een PDF met één pagina per foto, en de OCR leest de tekst. */
    @Test
    fun fotosWordenEenDocumentMetTekst() = runBlocking<Unit> {
        val fotos = List(2) { i ->
            val beeld = android.graphics.Bitmap.createBitmap(1200, 1600, android.graphics.Bitmap.Config.ARGB_8888).apply { eraseColor(android.graphics.Color.WHITE) }
            android.graphics.Canvas(beeld).drawText("Beste bewoner nummer ${i + 1}", 100f, 400f, Paint().apply { textSize = 70f })
            File(context.cacheDir, "foto$i.jpg").also { f -> f.outputStream().use { beeld.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, it) } }
        }
        val r = importer.importeerFotos(fotos.map { Papierfoto(Uri.fromFile(it).toString()) }, "Brief: 23/12") as ImportResultaat.Gelukt
        assertEquals("Brief 23 12", r.titel)
        assertEquals(2, r.aantalPaginas)
        val verwerker = DocumentVerwerker(db, DocumentOpslag(opslagMap))
        verwerker.leesTekst(r.documentId)
        nl.documind.app.ocr.TesseractOcr(context).use { ocr -> verwerker.herkenLegePaginas(r.documentId, ocr::herken) }
        assertTrue(repo.paginaTekst(r.documentId, 1)!!.contains("Beste bewoner nummer 2"))
        fotos.forEach { it.delete() }
    }

    /** Vier gekleurde vakken, opgeslagen als gedraaide foto (zoals camera's doen): alleen het gekozen vak komt in het document. */
    @Test
    fun alleenDeUitsnedeKomtInHetDocument() = runBlocking<Unit> {
        // Op de kant liggend opgeslagen; "90 graden draaien" maakt linksonder in het bestand linksboven voor de kijker
        val beeld = android.graphics.Bitmap.createBitmap(1600, 1200, android.graphics.Bitmap.Config.ARGB_8888).apply { eraseColor(android.graphics.Color.WHITE) }
        android.graphics.Canvas(beeld).drawRect(0f, 600f, 800f, 1200f, Paint().apply { color = android.graphics.Color.RED })
        val bestand = File(context.cacheDir, "gedraaid.jpg")
        bestand.outputStream().use { beeld.compress(android.graphics.Bitmap.CompressFormat.JPEG, 95, it) }
        android.media.ExifInterface(bestand).apply { setAttribute(android.media.ExifInterface.TAG_ORIENTATION, "6"); saveAttributes() }
        val r = importer.importeerFotos(listOf(Papierfoto(Uri.fromFile(bestand).toString(), Uitsnede(0f, 0f, 0.5f, 0.5f))), "Vak") as ImportResultaat.Gelukt
        val pdf = DocumentOpslag(opslagMap).bestand(repo.haalDocument(r.documentId)!!.bestandspad)
        android.graphics.pdf.PdfRenderer(android.os.ParcelFileDescriptor.open(pdf, android.os.ParcelFileDescriptor.MODE_READ_ONLY)).use { lezer ->
            lezer.openPage(0).use { p ->
                assertEquals(595 * 800 / 600, p.height)
                val uit = android.graphics.Bitmap.createBitmap(60, 80, android.graphics.Bitmap.Config.ARGB_8888)
                p.render(uit, null, null, android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                for ((x, y) in listOf(3 to 3, 56 to 3, 3 to 76, 56 to 76)) assertTrue("($x,$y)", android.graphics.Color.red(uit.getPixel(x, y)) > 200 && android.graphics.Color.green(uit.getPixel(x, y)) < 60)
            }
        }
        bestand.delete()
    }

    @Test
    fun gedeeldeTekstWordtEenDocument() = runBlocking {
        val r = importer.importeerTekst("Stukje", "Dit komt uit een andere app.") as ImportResultaat.Gelukt
        assertEquals("Stukje", r.titel)
        assertEquals(1, r.aantalPaginas)
    }

    /** beveiligd.pdf: één pagina, wachtwoord "test1234" (zelfgemaakt voor deze test). */
    @Test
    fun beveiligdePdfGaatOpenMetHetGoedeWachtwoord() = runBlocking<Unit> {
        val bestand = File(context.cacheDir, "beveiligd.pdf")
        InstrumentationRegistry.getInstrumentation().context.assets.open("invoer/beveiligd.pdf").use { i -> bestand.outputStream().use { i.copyTo(it) } }
        val uri = Uri.fromFile(bestand)
        assertEquals(uri, (importer.importeer(uri) as ImportResultaat.Mislukt).metWachtwoord)
        assertEquals(ImportResultaat.Reden.BEVEILIGD, (importer.importeer(uri, "fout") as ImportResultaat.Mislukt).reden)
        val r = importer.importeer(uri, "test1234") as ImportResultaat.Gelukt
        assertTrue(DocumentVerwerker(db, DocumentOpslag(opslagMap)).leesTekst(r.documentId))
        assertTrue(repo.paginaTekst(r.documentId, 0)!!.contains("geheim"))
        bestand.delete()
    }

    /** brief.jpg: verzonnen brief, scheef gefotografeerd met een donkere schaduw links. */
    @Test
    fun scheveFotoMetSchaduwIsLeesbaar() = runBlocking<Unit> {
        val bestand = File(context.cacheDir, "brief.jpg")
        InstrumentationRegistry.getInstrumentation().context.assets.open("invoer/brief.jpg").use { i -> bestand.outputStream().use { i.copyTo(it) } }
        val r = importer.importeerFotos(listOf(Papierfoto(Uri.fromFile(bestand).toString())), "Brief") as ImportResultaat.Gelukt
        val verwerker = DocumentVerwerker(db, DocumentOpslag(opslagMap))
        verwerker.leesTekst(r.documentId)
        nl.documind.app.ocr.TesseractOcr(context).use { ocr -> verwerker.herkenLegePaginas(r.documentId, ocr::herken) }
        val tekst = repo.paginaTekst(r.documentId, 0)!!.replace(Regex("\\s+"), " ")
        for (stuk in listOf("uw aanvraag voor een dakkapel", "artikel 2.29", "1,75 meter", "0,5 meter", "klantcontactcentrum", "Met vriendelijke groet")) assertTrue("$stuk niet in: $tekst", stuk in tekst)
        bestand.delete()
    }
}
