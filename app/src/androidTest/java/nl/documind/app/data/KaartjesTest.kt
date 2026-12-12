package nl.documind.app.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import nl.documind.app.ai.ChatBericht
import nl.documind.app.ai.LlmEngine
import nl.documind.app.ai.ModelToestand
import nl.documind.app.data.db.DocuMindDatabase
import nl.documind.app.data.db.DocumentEntity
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

/** Flashcards met een nagemaakt model: controle op de bronzin, hervatten en de herhaling. */
@RunWith(AndroidJUnit4::class)
class KaartjesTest {

    private class NepModel(val antwoorden: ArrayDeque<String>) : LlmEngine {
        /** Wat het model zegt als het zijn eigen kaartjes nakijkt. */
        var oordeel = "1: JA\n2: JA\n"
        override val toestand: StateFlow<ModelToestand> = MutableStateFlow(ModelToestand())
        override val redenNietBeschikbaar: String? = null
        override suspend fun laad() = true
        override suspend fun ontlaad() = Unit
        override suspend fun modelGewijzigd() = Unit
        override fun antwoord(vraag: String, systeem: String?, eerder: List<ChatBericht>, temperatuur: Double, patroon: String?, beeld: ByteArray?, geluid: ByteArray?): Flow<String> = flow {
            emit(if ("JA|NEE" in patroon.orEmpty()) oordeel else antwoorden.removeFirstOrNull() ?: error("op"))
        }
    }

    private fun kaartje(vraag: String, bronzin: String) = "V: $vraag\nA: a\nZ: $bronzin\n"

    private lateinit var db: DocuMindDatabase
    private val model = NepModel(ArrayDeque())
    private lateinit var kaartjes: Kaartjes
    private var documentId = 0L

    @Before
    fun opzetten() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext, DocuMindDatabase::class.java).build()
        kaartjes = Kaartjes(db, model, Samenvatter(db, model))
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
    fun alleenKaartjesMetEenEchteBronzin() = runBlocking {
        model.antwoorden += listOf(kaartje("Hoe lang?", "De beslistermijn is"), kaartje("Verzonnen?", "De beslistermijn is tien"), kaartje("hoe lang", "De beslistermijn is acht weken.")).joinToString("")
        model.antwoorden += listOf(kaartje("Wie?", "Het bevoegd gezag is de burgemeester."), kaartje("Hoe lang?", "Het bevoegd gezag is de burgemeester.")).joinToString("")
        val id = kaartjes.maakAan(documentId, Keuze.Paginas(0, 1), "Test")
        val stappen = mutableListOf<Pair<Int, Int>>()
        kaartjes.maak(id) { k, t -> stappen += k to t }
        assertEquals(listOf("Hoe lang?" to 0, "Wie?" to 1), kaartjes.volgKaartjes(id).first().map { it.vraag to it.paginaNr })
        assertEquals("De beslistermijn is acht weken.", kaartjes.volgKaartjes(id).first()[0].bronzin)
        assertEquals(listOf(0 to 2, 1 to 2, 2 to 2), stappen)
        val regel = kaartjes.volgStapel(id).first()!!
        assertTrue(regel.stapel.klaar)
        assertEquals(2 to 2, regel.totaal to regel.aanDeBeurt)
    }

    @Test
    fun afgekeurdKaartjeVervalt() = runBlocking {
        model.antwoorden += kaartje("Hoe lang?", "De beslistermijn is acht weken.") + kaartje("Waarom?", "De beslistermijn is acht weken.")
        model.oordeel = "1: NEE\n2: JA\n"
        val id = kaartjes.maakAan(documentId, Keuze.Paginas(0, 0), "Test")
        kaartjes.maak(id) { _, _ -> }
        assertEquals(listOf("Waarom?"), kaartjes.volgKaartjes(id).first().map { it.vraag })
    }

    @Test
    fun vragenUitHetDocumentZijnMeteenKlaar() = runBlocking {
        db.paginaDao().bewaar(listOf(PaginaEntity(documentId, 1, "1. Wie beslist hier eigenlijk over?\nAntwoord: De burgemeester.", "PDF")))
        assertTrue(kaartjes.eigenVragen(documentId, Keuze.Paginas(0, 0)).isEmpty()) // staat op een andere pagina
        val eigen = kaartjes.eigenVragen(documentId, Keuze.Paginas(0, 1))
        val id = kaartjes.maakAan(documentId, Keuze.Paginas(0, 1), "Test", eigen)
        val k = kaartjes.volgKaartjes(id).first().single()
        assertEquals(Triple("Wie beslist hier eigenlijk over?", "De burgemeester.", 1), Triple(k.vraag, k.antwoord, k.paginaNr))
        assertTrue(kaartjes.volgStapel(id).first()!!.stapel.klaar)
    }

    @Test
    fun hervatBijHetVolgendeDeel() = runBlocking {
        model.antwoorden += listOf(kaartje("Hoe lang?", "De beslistermijn is acht weken.")).joinToString("")
        val id = kaartjes.maakAan(documentId, Keuze.Paginas(0, 1), "Test")
        assertTrue(runCatching { kaartjes.maak(id) { _, _ -> } }.isFailure) // model is op bij deel 2
        assertTrue(!kaartjes.volgStapel(id).first()!!.stapel.klaar)
        model.antwoorden += "V: afgekapt\nA: antw" // te lang geworden: geen kaartjes, geen crash
        kaartjes.maak(id) { _, _ -> }
        assertEquals(1, kaartjes.volgStapel(id).first()!!.totaal)
        assertTrue(kaartjes.volgStapel(id).first()!!.stapel.klaar)
    }

    @Test
    fun gewetenKaartjeKomtPasLaterTerug() = runBlocking {
        model.antwoorden += listOf(kaartje("Hoe lang?", "De beslistermijn is acht weken.")).joinToString("")
        val id = kaartjes.maakAan(documentId, Keuze.Paginas(0, 0), "Test")
        kaartjes.maak(id) { _, _ -> }
        val regel = kaartjes.aanDeBeurt(0).single() // 0 = alle stapels
        assertEquals(documentId, regel.documentId)
        kaartjes.bewaarAntwoord(regel.kaartje.copy(geheugen = Fsrs.beoordeel(regel.kaartje.geheugen, Beoordeling.MAKKELIJK, System.currentTimeMillis())))
        assertTrue(kaartjes.aanDeBeurt(id).isEmpty())
        kaartjes.bewaarScore(id, 80)
        assertEquals(80, kaartjes.volgStapel(id).first()!!.stapel.score)
        kaartjes.verwijder(id)
        assertTrue(kaartjes.volgKaartjes(id).first().isEmpty())
    }
}
