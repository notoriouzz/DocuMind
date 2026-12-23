package nl.documind.app.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import nl.documind.app.ai.NoModelEngine
import nl.documind.app.data.db.DocuMindDatabase
import nl.documind.app.data.db.DocumentEntity
import nl.documind.app.data.db.KaartjeEntity
import nl.documind.app.data.db.PaginaEntity
import nl.documind.app.study.Beoordeling
import nl.documind.app.study.Fsrs
import nl.documind.app.study.Kaartjes
import nl.documind.app.study.Keuze
import nl.documind.app.study.Samenvatter
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Flashcards uit het document, en de herhaling. */
@RunWith(AndroidJUnit4::class)
class KaartjesTest {

    private lateinit var db: DocuMindDatabase
    private lateinit var kaartjes: Kaartjes
    private var documentId = 0L

    @Before
    fun opzetten() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext, DocuMindDatabase::class.java).build()
        kaartjes = Kaartjes(db, Samenvatter(db, NoModelEngine()))
        documentId = db.documentDao().voegToe(DocumentEntity(titel = "Wet", oorspronkelijkeNaam = "w.pdf", bestandspad = "x", hash = "h", grootteBytes = 1, aantalPaginas = 2, toegevoegdOp = 1))
        val vulling = " X".repeat(2500) // twee pagina's passen niet in één deel
        db.paginaDao().bewaar(listOf(
            PaginaEntity(documentId, 0, "De beslis-\ntermijn is acht weken.$vulling", "PDF"),
            PaginaEntity(documentId, 1, "Het bevoegd gezag is de burgemeester.$vulling", "PDF"),
        ))
    }

    @After
    fun sluit() = db.close()

    @Test
    fun vragenUitHetDocumentZijnMeteenKlaar() = runBlocking {
        db.paginaDao().bewaar(listOf(PaginaEntity(documentId, 1, "1. Wie beslist hier eigenlijk over?\nAntwoord: De burgemeester.", "PDF")))
        assertTrue(kaartjes.eigenVragen(documentId, Keuze.Paginas(0, 0)).isEmpty()) // staat op een andere pagina
        val eigen = kaartjes.eigenVragen(documentId, Keuze.Paginas(0, 1))
        val id = kaartjes.maakAan(documentId, Keuze.Paginas(0, 1), "Test", eigen)
        val k = kaartjes.volgKaartjes(id).first().single()
        assertEquals(Triple("Wie beslist hier eigenlijk over?", "De burgemeester.", 1), Triple(k.vraag, k.antwoord, k.paginaNr))
    }

    @Test
    fun gewetenKaartjeKomtPasLaterTerug() = runBlocking {
        val id = kaartjes.maakAan(documentId, Keuze.Paginas(0, 0), "Test", listOf(KaartjeEntity(stapelId = 0, vraag = "Hoe lang?", antwoord = "Acht weken", bronzin = "", paginaNr = 0)))
        val regel = kaartjes.aanDeBeurt(0).single() // 0 = alle stapels
        assertEquals(documentId, regel.documentId)
        kaartjes.bewaarAntwoord(regel.kaartje.copy(geheugen = Fsrs.beoordeel(regel.kaartje.geheugen, Beoordeling.MAKKELIJK, System.currentTimeMillis())))
        assertTrue(kaartjes.aanDeBeurt(id).isEmpty())
        kaartjes.bewaarScore(id, 80)
        assertEquals(80, kaartjes.volgStapel(id).first()!!.stapel.score)
        kaartjes.verwijder(id)
        assertTrue(kaartjes.volgKaartjes(id).first().isEmpty())
    }

    @Test
    fun eigenStapelStaatLosVanEenDocument() = runBlocking {
        val id = kaartjes.maakAan(null, null, " Zelf ", emptyList())
        kaartjes.voegToe(id, " Vraag? ", "Antwoord")
        val regel = kaartjes.volgStapels().first().single()
        assertEquals(listOf("Zelf", null, 1, 1), listOf(regel.stapel.naam, regel.document, regel.totaal, regel.aanDeBeurt))
        val k = kaartjes.aanDeBeurt(id).single()
        assertEquals(listOf("Vraag?", KaartjeEntity.GEEN_PAGINA, null), listOf(k.kaartje.vraag, k.kaartje.paginaNr, k.documentId))
        db.documentDao().verwijder(db.documentDao().volgAlle().first().single())
        assertEquals(1, kaartjes.volgKaartjes(id).first().size)
    }
}
