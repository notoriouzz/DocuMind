package nl.documind.app.data

import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import nl.documind.app.data.db.DocuMindDatabase
import nl.documind.app.data.db.DocumentEntity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Test op de telefoon met een tijdelijke database in het geheugen.
 * Raakt de echte gegevens van de app niet aan.
 */
@RunWith(AndroidJUnit4::class)
class DocumentRepositoryTest {

    private lateinit var db: DocuMindDatabase
    private lateinit var repo: DocumentRepository

    @Before
    fun maakDatabase() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, DocuMindDatabase::class.java).build()
        repo = DocumentRepository(db, DocumentOpslag(context.cacheDir.resolve("test-opslag")))
    }

    @After
    fun sluit() = db.close()

    private fun voorbeeld(hash: String = "abc") = DocumentEntity(
        titel = "Wetboek", oorspronkelijkeNaam = "wetboek.pdf", bestandspad = "documenten/$hash.pdf",
        hash = hash, grootteBytes = 1000, aantalPaginas = 10, toegevoegdOp = 1L,
    )

    @Test
    fun toevoegenHernoemenEnLeespositie() = runBlocking {
        val id = db.documentDao().voegToe(voorbeeld())
        repo.hernoem(id, "  Burgerlijk Wetboek  ")
        repo.bewaarLeespositie(id, 7)

        val doc = repo.haalDocument(id)!!
        assertEquals("Burgerlijk Wetboek", doc.titel)
        assertEquals(7, doc.laatstePagina)
        assertTrue(doc.laatstGeopendOp != null)
        // Voorlezen bewaart de plek, maar telt niet als openen
        repo.bewaarLeespositie(id, 8, geopend = false)
        assertEquals(8 to doc.laatstGeopendOp, repo.haalDocument(id)!!.let { it.laatstePagina to it.laatstGeopendOp })
        assertEquals(1, repo.volgDocumenten().first().size)
        assertEquals(1000L, repo.volgTotaleGrootte().first())
    }

    @Test(expected = SQLiteConstraintException::class)
    fun zelfdeHashMagNietTweeKeer(): Unit = runBlocking {
        db.documentDao().voegToe(voorbeeld("dubbel"))
        db.documentDao().voegToe(voorbeeld("dubbel"))
    }

    @Test
    fun mapVerwijderenLaatDocumentStaan() = runBlocking {
        val mapId = repo.maakMap("Studie")
        val docId = db.documentDao().voegToe(voorbeeld())
        repo.verplaatsNaarMap(docId, mapId)
        assertEquals(mapId, repo.haalDocument(docId)!!.mapId)

        repo.verwijderMap(mapId)
        assertNull(repo.haalDocument(docId)!!.mapId)
    }

    @Test(expected = NaamBestaatAlException::class)
    fun mapNaamZonderHoofdletterverschil(): Unit = runBlocking {
        repo.maakMap("Tentamens")
        repo.maakMap("tentamens ")
    }

    @Test(expected = NaamBestaatAlException::class)
    fun mapHernoemenNaarBestaandeNaam(): Unit = runBlocking {
        repo.maakMap("Recht")
        val id = repo.maakMap("Studie")
        repo.hernoemMap(id, "studie") // eigen naam anders schrijven mag
        repo.hernoemMap(id, "RECHT")  // naam van een andere map niet
    }

    @Test
    fun tagsToevoegenZonderDubbele() = runBlocking {
        val docId = db.documentDao().voegToe(voorbeeld())
        repo.voegTagToe(docId, "Recht")
        repo.voegTagToe(docId, "recht") // zelfde tag, andere hoofdletters
        repo.voegTagToe(docId, "Tentamen")

        assertEquals(listOf("Recht", "Tentamen"), repo.volgTagsVan(docId).first().map { it.naam })
        assertEquals(2, repo.volgTags().first().size)
    }

    @Test
    fun documentVerwijderenHaaltTagKoppelingWeg() = runBlocking {
        val docId = db.documentDao().voegToe(voorbeeld())
        repo.voegTagToe(docId, "Recht")
        db.documentDao().verwijder(repo.haalDocument(docId)!!)

        assertTrue(repo.volgTagKoppelingen().first().isEmpty())
        assertEquals(1, repo.volgTags().first().size) // de tag zelf blijft bestaan
    }
}
