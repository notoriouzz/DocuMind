package nl.documind.app.data

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import nl.documind.app.data.db.DocuMindDatabase
import nl.documind.app.data.db.DocumentEntity
import nl.documind.app.data.db.PaginaEntity
import nl.documind.app.data.db.TekstBron
import nl.documind.app.data.db.Zoektreffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Zoekindex (FTS4) op de telefoon: zoeken, markeren, bijwerken bij OCR en de migratie 2 → 3. */
@RunWith(AndroidJUnit4::class)
class ZoekTest {

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), DocuMindDatabase::class.java)

    private lateinit var db: DocuMindDatabase
    private lateinit var zoeken: ZoekRepository
    private var docId = 0L

    @Before
    fun opzetten() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, DocuMindDatabase::class.java).build()
        zoeken = ZoekRepository(db)
        docId = db.documentDao().voegToe(
            DocumentEntity(titel = "Omgevingsbesluit", oorspronkelijkeNaam = "o.pdf", bestandspad = "x", hash = "h",
                grootteBytes = 1, aantalPaginas = 3, toegevoegdOp = 1)
        )
        db.paginaDao().bewaar(
            listOf(
                PaginaEntity(docId, 0, "AFDELING 10.3 OMGEVINGSVISIES\nArtikel 10.7 motiveringsplicht", TekstBron.PDF.name),
                PaginaEntity(docId, 1, "De café-eigenaar vraagt een omgevingsvergunning aan.", TekstBron.PDF.name),
                PaginaEntity(docId, 2, "", TekstBron.LEEG.name),
            )
        )
    }

    @After
    fun sluit() = db.close()

    @Test
    fun zoektMetBeginVanWoordEnZonderHoofdletters() = runBlocking {
        val treffers = zoeken.zoek("omgev").flatMap { it.treffers }
        assertEquals(listOf(0, 1), treffers.map { it.paginaNr })
        assertTrue(treffers.first().fragment.contains(Zoektreffer.BEGIN))
    }

    @Test
    fun alleWoordenMoetenVoorkomen() = runBlocking {
        assertEquals(listOf(0), zoeken.zoek("artikel motiveringsplicht").flatMap { it.treffers }.map { it.paginaNr })
        assertTrue(zoeken.zoek("artikel vergunning").isEmpty())
    }

    @Test
    fun accentenMakenNietUit() = runBlocking {
        assertEquals(listOf(1), zoeken.zoek("cafe").flatMap { it.treffers }.map { it.paginaNr })
    }

    /** Een dik boek mag een brief niet uit de lijst drukken: vroeger stopte zoeken na 300 pagina's op volgorde van titel. */
    @Test
    fun elkDocumentKomtInDeLijst() = runBlocking {
        suspend fun document(titel: String, paginas: Int) = db.documentDao().voegToe(
            DocumentEntity(titel = titel, oorspronkelijkeNaam = "", bestandspad = titel, hash = titel, grootteBytes = 1, aantalPaginas = paginas, toegevoegdOp = 1)
        ).also { id -> db.paginaDao().bewaar(List(paginas) { PaginaEntity(id, it, "De gemeente beslist.", TekstBron.PDF.name) }) }
        val boek = document("Boek", 400)
        val brief = document("Zorgbrief", 1)
        val groepen = zoeken.zoek("gemeente")
        assertEquals(listOf(boek to 400, brief to 1), groepen.map { it.documentId to it.aantal })
        assertEquals(List(ZoekRepository.PER_DOCUMENT) { it }, groepen.first().treffers.map { it.paginaNr })
        // Het kortste document wordt ook het eerst gelezen
        assertEquals(listOf(brief, docId, boek), db.documentDao().nogTeVerwerken())
    }

    @Test
    fun ocrTekstWordtVindbaar() = runBlocking {
        assertTrue(zoeken.zoek("wetboek").isEmpty())
        db.paginaDao().bewaar(listOf(PaginaEntity(docId, 2, "Burgerlijk Wetboek artikel 1", TekstBron.OCR.name)))
        assertEquals(listOf(2), zoeken.paginasMetTreffer(docId, "wetboek"))
    }

    @Test
    fun verwijderdDocumentNietMeerGevonden() = runBlocking {
        db.documentDao().verwijder(db.documentDao().haal(docId)!!)
        assertTrue(zoeken.zoek("omgev").isEmpty())
    }

    @Test
    fun migratie2Naar3BouwtIndexVoorBestaandePaginas() {
        helper.createDatabase(DB, 2).apply {
            execSQL("INSERT INTO documenten (id, titel, oorspronkelijkeNaam, bestandspad, hash, grootteBytes, aantalPaginas, toegevoegdOp, laatstePagina, favoriet, verwerkStatus, verwerktePaginas) VALUES (1, 'Wet', 'w.pdf', 'x', 'h', 1, 1, 1, 0, 0, 'KLAAR', 1)")
            execSQL("INSERT INTO paginas (documentId, paginaNr, tekst, bron) VALUES (1, 0, 'Bestemmingsplan en omgevingsvisie', 'PDF')")
            close()
        }
        val db3 = helper.runMigrationsAndValidate(DB, 3, true, DocuMindDatabase.MIGRATIE_2_3)
        db3.query("SELECT COUNT(*) FROM paginas_fts WHERE paginas_fts MATCH 'omgevings*'").use { c ->
            c.moveToFirst(); assertEquals(1, c.getInt(0))
        }
        db3.close()
    }

    private companion object {
        const val DB = "migratie-zoek-test.db"
    }
}
