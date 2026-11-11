package nl.documind.app.data

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import nl.documind.app.data.db.DocuMindDatabase
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Controleert dat een database van versie 1 netjes naar versie 2 gaat, zonder gegevensverlies. */
@RunWith(AndroidJUnit4::class)
class MigratieTest {

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), DocuMindDatabase::class.java)

    @Test
    fun versie1Naar2BehoudtDocumenten() {
        helper.createDatabase(DB, 1).apply {
            execSQL(
                "INSERT INTO documenten (titel, oorspronkelijkeNaam, bestandspad, hash, grootteBytes, aantalPaginas, toegevoegdOp, laatstePagina, favoriet) " +
                    "VALUES ('Wetboek', 'wetboek.pdf', 'documenten/abc.pdf', 'abc', 1000, 10, 1, 3, 1)"
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(DB, 2, true)
        db.query("SELECT titel, laatstePagina, favoriet, verwerkStatus, verwerktePaginas FROM documenten").use { c ->
            c.moveToFirst()
            assertEquals("Wetboek", c.getString(0))
            assertEquals(3, c.getInt(1))
            assertEquals(1, c.getInt(2))
            assertEquals("WACHT", c.getString(3))
            assertEquals(0, c.getInt(4))
        }
        db.query("SELECT COUNT(*) FROM paginas").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
        db.close()
    }

    private companion object {
        const val DB = "migratie-test.db"
    }
}
