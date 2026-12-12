package nl.documind.app.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import nl.documind.app.ai.ChatBericht
import nl.documind.app.ai.LlmEngine
import nl.documind.app.ai.ModelToestand
import nl.documind.app.data.db.DocuMindDatabase
import nl.documind.app.data.db.DocumentEntity
import nl.documind.app.data.db.PaginaEntity
import nl.documind.app.data.db.StukEntity
import nl.documind.app.study.Keuze
import nl.documind.app.study.Samenvatter
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Samenvatten met een nagemaakt model: hoofdstukken of pagina's kiezen, hervatten, en opnieuw beginnen bij een andere indeling. */
@RunWith(AndroidJUnit4::class)
class SamenvatterTest {

    /** Geeft "samenvatting N"; valt uit bij beurt [stukBij]. */
    private class NepModel(var stukBij: Int = -1) : LlmEngine {
        var beurten = 0
        var laatste = ""
        override val toestand: StateFlow<ModelToestand> = MutableStateFlow(ModelToestand())
        override val redenNietBeschikbaar: String? = null
        override suspend fun laad() = true
        override suspend fun ontlaad() = Unit
        override suspend fun modelGewijzigd() = Unit
        override fun antwoord(vraag: String, systeem: String?, eerder: List<ChatBericht>, temperatuur: Double, patroon: String?, beeld: ByteArray?, geluid: ByteArray?): Flow<String> = flow {
            beurten++
            laatste = vraag
            check(beurten != stukBij) { "stuk" }
            emit("samenvatting ")
            emit("$beurten")
        }
    }

    private lateinit var db: DocuMindDatabase
    private val model = NepModel()
    private lateinit var samenvatter: Samenvatter
    private var documentId = 0L

    @Before
    fun opzetten() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext, DocuMindDatabase::class.java).build()
        samenvatter = Samenvatter(db, model)
        documentId = db.documentDao().voegToe(DocumentEntity(titel = "Wet", oorspronkelijkeNaam = "w.pdf", bestandspad = "x", hash = "h", grootteBytes = 1, aantalPaginas = 5, toegevoegdOp = 1))
        // Hoofdstuk 1: 4 stukken = 2 delen; hoofdstuk 2: 1 deel
        db.structuurDao().voegStukkenToe((0..4).map { StukEntity(documentId = documentId, volgorde = it, paginaVan = it, paginaTot = it, context = if (it < 4) "Hoofdstuk 1" else "Hoofdstuk 2", tekst = "x".repeat(3000)) })
        db.paginaDao().bewaar((0..4).map { PaginaEntity(documentId, it, "pagina $it", "PDF") })
    }

    @After
    fun sluit() = db.close()

    private suspend fun lagen(id: Long) = db.samenvattingDao().delen(id).groupBy { it.laag }.mapValues { it.value.size }
    private suspend fun klaar(id: Long) = db.samenvattingDao().haal(id)!!.klaar

    @Test
    fun alleHoofdstukkenMakenAlleLagen() = runBlocking {
        val id = samenvatter.maakAan(documentId, Keuze.Hoofdstukken(listOf(0, 1)), "Alles")
        val stappen = mutableListOf<Pair<Int, Int>>()
        samenvatter.maak(id) { k, t -> stappen += k to t }
        assertEquals(mapOf(0 to 1, 1 to 2, 2 to 2), lagen(id))
        assertEquals((0..5).map { it to 5 }, stappen)
        assertTrue(klaar(id))
    }

    @Test
    fun eenHoofdstuk() = runBlocking {
        val id = samenvatter.maakAan(documentId, Keuze.Hoofdstukken(listOf(1)), "Hoofdstuk 2")
        samenvatter.maak(id) { _, _ -> }
        assertEquals(mapOf(1 to 1), lagen(id))
        assertEquals(1, model.beurten)
        samenvatter.hernoem(id, " Mijn naam ")
        assertEquals("Mijn naam", samenvatter.naam(id))
    }

    @Test
    fun alleenDeGekozenPaginas() = runBlocking {
        val id = samenvatter.maakAan(documentId, Keuze.Paginas(1, 2), "Pagina 2–3")
        samenvatter.maak(id) { _, _ -> }
        assertTrue("pagina 1" in model.laatste && "pagina 2" in model.laatste)
        assertTrue("pagina 0" !in model.laatste && "pagina 3" !in model.laatste)
        assertTrue(klaar(id))
    }

    @Test
    fun paginasZonderTekstGevenEenFout() = runBlocking {
        assertTrue(runCatching { samenvatter.maakAan(documentId, Keuze.Paginas(50, 60), "x") }.isFailure)
    }

    @Test
    fun hervatWaarHetWas() = runBlocking {
        val id = samenvatter.maakAan(documentId, Keuze.Hoofdstukken(listOf(0, 1)), "Alles")
        model.stukBij = 3
        assertTrue(runCatching { samenvatter.maak(id) { _, _ -> } }.isFailure)
        assertEquals(mapOf(2 to 2), lagen(id))
        assertTrue(!klaar(id))
        model.stukBij = -1
        samenvatter.maak(id) { _, _ -> }
        assertEquals(mapOf(0 to 1, 1 to 2, 2 to 2), lagen(id))
        assertEquals(3 + 3, model.beurten) // de 2 delen niet opnieuw
    }

    @Test
    fun andereIndelingBegintOpnieuw() = runBlocking {
        val id = samenvatter.maakAan(documentId, Keuze.Hoofdstukken(listOf(0, 1)), "Alles")
        samenvatter.maak(id) { _, _ -> }
        db.structuurDao().wisStukken(documentId)
        db.structuurDao().voegStukkenToe((0..1).map { StukEntity(documentId = documentId, volgorde = it, paginaVan = it, paginaTot = it, context = "Hoofdstuk ${it + 1}", tekst = "kort") })
        samenvatter.maak(id) { _, _ -> }
        assertEquals(mapOf(0 to 1, 1 to 2), lagen(id))
    }
}
