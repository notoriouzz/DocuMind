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
import nl.documind.app.data.db.StukEntity
import nl.documind.app.study.Samenvatter
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Samenvatten in lagen met een nagemaakt model: volgorde, hervatten en opnieuw beginnen bij een andere indeling. */
@RunWith(AndroidJUnit4::class)
class SamenvatterTest {

    /** Geeft "samenvatting N"; valt uit bij beurt [stukBij]. */
    private class NepModel(var stukBij: Int = -1) : LlmEngine {
        var beurten = 0
        override val toestand: StateFlow<ModelToestand> = MutableStateFlow(ModelToestand())
        override val redenNietBeschikbaar: String? = null
        override suspend fun laad() = true
        override suspend fun ontlaad() = Unit
        override suspend fun modelGewijzigd() = Unit
        override fun antwoord(vraag: String, systeem: String?, eerder: List<ChatBericht>, temperatuur: Double): Flow<String> = flow {
            beurten++
            check(beurten != stukBij) { "stuk" }
            emit("samenvatting ")
            emit("$beurten")
        }
    }

    private lateinit var db: DocuMindDatabase
    private val model = NepModel()
    private lateinit var samenvatter: Samenvatter
    private var id = 0L

    @Before
    fun opzetten() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext, DocuMindDatabase::class.java).build()
        samenvatter = Samenvatter(db, model)
        id = db.documentDao().voegToe(DocumentEntity(titel = "Wet", oorspronkelijkeNaam = "w.pdf", bestandspad = "x", hash = "h", grootteBytes = 1, aantalPaginas = 9, toegevoegdOp = 1))
        // Hoofdstuk 1: 8 stukken = 2 delen; hoofdstuk 2: 1 deel
        db.structuurDao().voegStukkenToe((0..8).map { StukEntity(documentId = id, volgorde = it, paginaVan = it, paginaTot = it, context = if (it < 8) "Hoofdstuk 1" else "Hoofdstuk 2", tekst = "x".repeat(3000)) })
    }

    @After
    fun sluit() = db.close()

    private suspend fun lagen() = db.samenvattingDao().van(id).groupBy { it.laag }.mapValues { it.value.size }

    @Test
    fun maaktAlleLagen() = runBlocking {
        val stappen = mutableListOf<Pair<Int, Int>>()
        samenvatter.maak(id) { k, t -> stappen += k to t }
        assertEquals(mapOf(0 to 1, 1 to 2, 2 to 2), lagen())
        assertEquals((0..5).map { it to 5 }, stappen)
        assertEquals(5, model.beurten)
    }

    @Test
    fun hervatWaarHetWas() = runBlocking {
        model.stukBij = 3
        assertTrue(runCatching { samenvatter.maak(id) { _, _ -> } }.isFailure)
        assertEquals(mapOf(2 to 2), lagen())
        model.stukBij = -1
        samenvatter.maak(id) { _, _ -> }
        assertEquals(mapOf(0 to 1, 1 to 2, 2 to 2), lagen())
        assertEquals(3 + 3, model.beurten) // de 2 delen niet opnieuw
    }

    @Test
    fun andereIndelingBegintOpnieuw() = runBlocking {
        samenvatter.maak(id) { _, _ -> }
        db.structuurDao().wisStukken(id)
        db.structuurDao().voegStukkenToe(listOf(StukEntity(documentId = id, volgorde = 0, paginaVan = 0, paginaTot = 4, context = "", tekst = "kort")))
        samenvatter.maak(id) { _, _ -> }
        val s = db.samenvattingDao().van(id)
        assertEquals(listOf(0, 1), s.map { it.laag }.sorted())
        assertEquals(1, s.map { it.tekst }.distinct().size)
    }
}
