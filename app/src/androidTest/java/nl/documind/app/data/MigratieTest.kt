package nl.documind.app.data

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import nl.documind.app.data.db.DocuMindDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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

    @Test
    fun versie3Naar4ZetKlaarTerugOpStructuur() {
        helper.createDatabase(DB4, 3).apply {
            execSQL("INSERT INTO documenten (id, titel, oorspronkelijkeNaam, bestandspad, hash, grootteBytes, aantalPaginas, toegevoegdOp, laatstePagina, favoriet, verwerkStatus, verwerktePaginas) VALUES (1, 'Wet', 'w.pdf', 'x', 'h', 1, 1, 1, 0, 0, 'KLAAR', 1)")
            execSQL("INSERT INTO documenten (id, titel, oorspronkelijkeNaam, bestandspad, hash, grootteBytes, aantalPaginas, toegevoegdOp, laatstePagina, favoriet, verwerkStatus, verwerktePaginas) VALUES (2, 'Nieuw', 'n.pdf', 'y', 'g', 1, 1, 1, 0, 0, 'WACHT', 0)")
            close()
        }
        val db = helper.runMigrationsAndValidate(DB4, 4, true, DocuMindDatabase.MIGRATIE_3_4)
        db.query("SELECT verwerkStatus FROM documenten ORDER BY id").use { c ->
            c.moveToFirst(); assertEquals("STRUCTUUR", c.getString(0))
            c.moveToNext(); assertEquals("WACHT", c.getString(0))
        }
        db.close()
    }

    @Test
    fun versie4Naar5MaaktNotitietabellen() {
        helper.createDatabase(DB5, 4).apply {
            execSQL("INSERT INTO documenten (id, titel, oorspronkelijkeNaam, bestandspad, hash, grootteBytes, aantalPaginas, toegevoegdOp, laatstePagina, favoriet, verwerkStatus, verwerktePaginas) VALUES (1, 'Wet', 'w.pdf', 'x', 'h', 1, 1, 1, 0, 0, 'KLAAR', 1)")
            close()
        }
        val db = helper.runMigrationsAndValidate(DB5, 5, true, DocuMindDatabase.MIGRATIE_4_5)
        db.execSQL("PRAGMA foreign_keys = ON") // Room doet dit in de app altijd; de ruwe testdatabase niet
        db.execSQL("INSERT INTO notities (documentId, paginaNr, tekst, aangemaaktOp, gewijzigdOp) VALUES (1, 0, 'Belangrijk', 1, 1)")
        db.execSQL("INSERT INTO bladwijzers (documentId, paginaNr, aangemaaktOp) VALUES (1, 0, 1)")
        db.execSQL("DELETE FROM documenten WHERE id = 1") // notities en bladwijzers gaan mee weg
        db.query("SELECT (SELECT COUNT(*) FROM notities) + (SELECT COUNT(*) FROM bladwijzers)").use { c ->
            c.moveToFirst(); assertEquals(0, c.getInt(0))
        }
        db.close()
    }

    @Test
    fun versie5Naar6MaaktXpTabel() {
        helper.createDatabase(DB6, 5).apply {
            execSQL("INSERT INTO documenten (id, titel, oorspronkelijkeNaam, bestandspad, hash, grootteBytes, aantalPaginas, toegevoegdOp, laatstePagina, favoriet, verwerkStatus, verwerktePaginas) VALUES (1, 'Wet', 'w.pdf', 'x', 'h', 1, 1, 1, 0, 0, 'KLAAR', 1)")
            close()
        }
        val db = helper.runMigrationsAndValidate(DB6, 6, true)
        db.execSQL("INSERT OR IGNORE INTO xp (sleutel, soort, punten, dag, tijd) VALUES ('pagina:1:0:1', 'PAGINA_GELEZEN', 1, 1, 0)")
        db.execSQL("INSERT OR IGNORE INTO xp (sleutel, soort, punten, dag, tijd) VALUES ('pagina:1:0:1', 'PAGINA_GELEZEN', 1, 1, 0)") // zelfde sleutel telt niet twee keer
        db.query("SELECT COUNT(*), (SELECT COUNT(*) FROM documenten) FROM xp").use { c ->
            c.moveToFirst(); assertEquals(1, c.getInt(0)); assertEquals(1, c.getInt(1))
        }
        db.close()
    }

    @Test
    fun versie6Naar7MaaktChattabellen() {
        helper.createDatabase(DB7, 6).apply {
            execSQL("INSERT INTO documenten (id, titel, oorspronkelijkeNaam, bestandspad, hash, grootteBytes, aantalPaginas, toegevoegdOp, laatstePagina, favoriet, verwerkStatus, verwerktePaginas) VALUES (1, 'Wet', 'w.pdf', 'x', 'h', 1, 1, 1, 0, 0, 'KLAAR', 1)")
            close()
        }
        val db = helper.runMigrationsAndValidate(DB7, 7, true)
        db.execSQL("PRAGMA foreign_keys = ON")
        db.execSQL("INSERT INTO gesprekken (id, titel, aangemaaktOp, gewijzigdOp, documentId) VALUES (1, 'Vraag', 1, 1, 1)")
        db.execSQL("INSERT INTO berichten (gesprekId, vanGebruiker, tekst, tijd) VALUES (1, 1, 'Hallo', 1)")
        db.execSQL("DELETE FROM documenten WHERE id = 1") // gesprek blijft, zonder document
        db.query("SELECT documentId, metDocumenten, (SELECT bronnen FROM berichten) FROM gesprekken").use { c ->
            c.moveToFirst(); assertEquals(true, c.isNull(0)); assertEquals(0, c.getInt(1)); assertEquals("", c.getString(2))
        }
        db.execSQL("DELETE FROM gesprekken") // berichten gaan mee weg
        db.query("SELECT COUNT(*) FROM berichten").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
        db.close()
    }

    @Test
    fun versie7Naar8VultZoekindexOpStukken() {
        helper.createDatabase(DB8, 7).apply {
            execSQL("INSERT INTO documenten (id, titel, oorspronkelijkeNaam, bestandspad, hash, grootteBytes, aantalPaginas, toegevoegdOp, laatstePagina, favoriet, verwerkStatus, verwerktePaginas) VALUES (1, 'Wet', 'w.pdf', 'x', 'h', 1, 1, 1, 0, 0, 'KLAAR', 1)")
            execSQL("INSERT INTO stukken (id, documentId, volgorde, paginaVan, paginaTot, context, tekst) VALUES (5, 1, 0, 9, 10, 'Artikel 4.24 (advies)', 'Het dagelijks bestuur van het waterschap is adviseur.')")
            close()
        }
        val db = helper.runMigrationsAndValidate(DB8, 8, true, DocuMindDatabase.MIGRATIE_7_8)
        // Bestaand stuk is meteen vindbaar, ook op de kop
        db.query("SELECT docid FROM stukken_fts WHERE stukken_fts MATCH 'waterschap'").use { c -> c.moveToFirst(); assertEquals(5, c.getInt(0)) }
        db.query("SELECT COUNT(*) FROM stukken_fts WHERE stukken_fts MATCH '\"4 24\"'").use { c -> c.moveToFirst(); assertEquals(1, c.getInt(0)) }
        // Nieuw stuk komt via de triggers in de index
        db.execSQL("INSERT INTO stukken (id, documentId, volgorde, paginaVan, paginaTot, context, tekst) VALUES (6, 1, 1, 11, 11, '', 'Gedeputeerde staten')")
        db.query("SELECT COUNT(*) FROM stukken_fts WHERE stukken_fts MATCH 'gedeputeerde'").use { c -> c.moveToFirst(); assertEquals(1, c.getInt(0)) }
        db.close()
    }

    @Test
    fun versie8Naar9HaaltXpTabelWegEnBehoudtDocumenten() {
        helper.createDatabase(DB9, 8).apply {
            execSQL("INSERT INTO documenten (id, titel, oorspronkelijkeNaam, bestandspad, hash, grootteBytes, aantalPaginas, toegevoegdOp, laatstePagina, favoriet, verwerkStatus, verwerktePaginas) VALUES (1, 'Wet', 'w.pdf', 'x', 'h', 1, 1, 1, 0, 0, 'KLAAR', 1)")
            execSQL("INSERT INTO xp (sleutel, soort, punten, dag, tijd) VALUES ('pagina:1:0:1', 'PAGINA_GELEZEN', 1, 1, 0)")
            close()
        }
        val db = helper.runMigrationsAndValidate(DB9, 9, true, DocuMindDatabase.MIGRATIE_8_9)
        db.query("SELECT COUNT(*) FROM sqlite_master WHERE name = 'xp'").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
        db.query("SELECT COUNT(*) FROM documenten").use { c -> c.moveToFirst(); assertEquals(1, c.getInt(0)) }
        db.close()
    }

    @Test
    fun versie10Naar12MaaktSamenvattingen() {
        helper.createDatabase(DB12, 10).apply {
            execSQL("INSERT INTO documenten (id, titel, oorspronkelijkeNaam, bestandspad, hash, grootteBytes, aantalPaginas, toegevoegdOp, laatstePagina, favoriet, verwerkStatus, verwerktePaginas) VALUES (1, 'Wet', 'w.pdf', 'x', 'h', 1, 1, 1, 0, 0, 'KLAAR', 1)")
            close()
        }
        val db = helper.runMigrationsAndValidate(DB12, 12, true, DocuMindDatabase.MIGRATIE_11_12)
        db.execSQL("PRAGMA foreign_keys = ON")
        db.execSQL("INSERT INTO samenvattingen (id, documentId, naam, keuze, paginaVan, paginaTot, klaar, aangemaaktOp) VALUES (7, 1, 'Pagina 1', 'p0-0', 0, 0, 1, 1)")
        db.execSQL("INSERT INTO samenvatting_delen (samenvattingId, laag, volgorde, hoofdstuk, titel, paginaVan, paginaTot, tekst) VALUES (7, 1, 0, 0, '', 0, 0, 'Kort')")
        db.execSQL("DELETE FROM documenten WHERE id = 1") // samenvatting en delen gaan mee weg
        db.query("SELECT (SELECT COUNT(*) FROM samenvattingen) + (SELECT COUNT(*) FROM samenvatting_delen)").use { c -> c.moveToFirst(); assertEquals(0, c.getInt(0)) }
        db.close()
    }

    @Test
    fun versie12Naar13MaaktFlashcards() {
        helper.createDatabase(DB13, 12).apply {
            execSQL("INSERT INTO documenten (id, titel, oorspronkelijkeNaam, bestandspad, hash, grootteBytes, aantalPaginas, toegevoegdOp, laatstePagina, favoriet, verwerkStatus, verwerktePaginas) VALUES (1, 'Wet', 'w.pdf', 'x', 'h', 1, 1, 1, 0, 0, 'KLAAR', 1)")
            execSQL("INSERT INTO samenvattingen (id, documentId, naam, keuze, paginaVan, paginaTot, klaar, aangemaaktOp) VALUES (7, 1, 'Pagina 1', 'p0-0', 0, 0, 1, 1)")
            close()
        }
        val db = helper.runMigrationsAndValidate(DB13, 13, true)
        db.query("SELECT COUNT(*) FROM samenvattingen").use { c -> c.moveToFirst(); assertEquals(1, c.getInt(0)) } // bestaande blijven
        db.close()
    }

    @Test
    fun versie13Naar14GeeftStapelsEenScore() {
        helper.createDatabase(DB14, 13).apply {
            execSQL("INSERT INTO documenten (id, titel, oorspronkelijkeNaam, bestandspad, hash, grootteBytes, aantalPaginas, toegevoegdOp, laatstePagina, favoriet, verwerkStatus, verwerktePaginas) VALUES (1, 'Wet', 'w.pdf', 'x', 'h', 1, 1, 1, 0, 0, 'KLAAR', 1)")
            execSQL("INSERT INTO stapels (id, documentId, naam, keuze, delenKlaar, klaar, aangemaaktOp) VALUES (5, 1, 'Pagina 1', 'p0-0', 1, 1, 1)")
            close()
        }
        val db = helper.runMigrationsAndValidate(DB14, 14, true)
        db.query("SELECT naam, score FROM stapels").use { c -> c.moveToFirst(); assertEquals("Pagina 1", c.getString(0)); assertTrue(c.isNull(1)) }
        db.close()
    }

    @Test
    fun versie14Naar15HoudtEigenMarkeerwoorden() {
        helper.createDatabase(DB15, 14).apply {
            execSQL("INSERT INTO documenten (id, titel, oorspronkelijkeNaam, bestandspad, hash, grootteBytes, aantalPaginas, toegevoegdOp, laatstePagina, favoriet, verwerkStatus, verwerktePaginas) VALUES (1, 'Wet', 'w.pdf', 'x', 'h', 1, 1, 1, 0, 0, 'KLAAR', 1)")
            execSQL("INSERT INTO markeerwoorden (documentId, woord, kleur) VALUES (1, 'water', 1)")
            close()
        }
        val db = helper.runMigrationsAndValidate(DB15, 15, true)
        db.query("SELECT woord, doorAi FROM markeerwoorden").use { c -> c.moveToFirst(); assertEquals("water", c.getString(0)); assertEquals(0, c.getInt(1)) }
        db.close()
    }

    @Test
    fun versie15Naar16HoudtGesprekken() {
        helper.createDatabase(DB16, 15).apply {
            execSQL("INSERT INTO gesprekken (id, titel, aangemaaktOp, gewijzigdOp, metDocumenten, documentId) VALUES (3, 'Vraag', 1, 1, 1, 2)")
            close()
        }
        val db = helper.runMigrationsAndValidate(DB16, 16, true)
        db.query("SELECT titel, documentId, pagina FROM gesprekken").use { c -> c.moveToFirst(); assertEquals("Vraag", c.getString(0)); assertEquals(2, c.getInt(1)); assertTrue(c.isNull(2)) }
        db.close()
    }

    @Test
    fun versie16Naar17HoudtStapelsEnKaartjes() {
        helper.createDatabase(DB17, 16).apply {
            execSQL("INSERT INTO documenten (id, titel, oorspronkelijkeNaam, bestandspad, hash, grootteBytes, aantalPaginas, toegevoegdOp, laatstePagina, favoriet, verwerkStatus, verwerktePaginas) VALUES (1, 'Wet', 'w.pdf', 'x', 'h', 1, 1, 1, 0, 0, 'KLAAR', 1)")
            execSQL("INSERT INTO stapels (id, documentId, naam, keuze, delenKlaar, klaar, aangemaaktOp, score) VALUES (5, 1, 'Alles', 'p0-1', 0, 1, 7, 80)")
            execSQL("INSERT INTO kaartjes (stapelId, vraag, antwoord, bronzin, paginaNr, stabiliteit, moeilijkheid, fase, stap, laatst, volgende) VALUES (5, 'V', 'A', '', 3, 1, 1, 'HERHALEN', 0, 1, 2)")
            execSQL("INSERT INTO markeerwoorden (documentId, woord, kleur, doorAi) VALUES (1, 'water', 1, 1)")
            close()
        }
        val db = helper.runMigrationsAndValidate(DB17, 17, true, DocuMindDatabase.MIGRATIE_16_17)
        db.query("SELECT s.naam, s.score, s.documentId, k.vraag, k.volgende FROM stapels s JOIN kaartjes k ON k.stapelId = s.id").use { c ->
            c.moveToFirst(); assertEquals(1, c.count); assertEquals("Alles", c.getString(0)); assertEquals(80, c.getInt(1)); assertEquals(1, c.getInt(2)); assertEquals("V", c.getString(3)); assertEquals(2, c.getInt(4))
        }
        db.query("SELECT woord FROM markeerwoorden").use { c -> c.moveToFirst(); assertEquals("water", c.getString(0)) }
        db.query("PRAGMA foreign_key_check").use { c -> assertEquals(0, c.count) }
        db.close()
    }

    private companion object {
        const val DB17 = "migratie-test-17.db"
        const val DB16 = "migratie-test-16.db"
        const val DB15 = "migratie-test-15.db"
        const val DB14 = "migratie-test-14.db"
        const val DB12 = "migratie-test-12.db"
        const val DB13 = "migratie-test-13.db"
        const val DB9 = "migratie-test-9.db"
        const val DB8 = "migratie-test-8.db"
        const val DB7 = "migratie-test-7.db"
        const val DB6 = "migratie-test-6.db"
        const val DB5 = "migratie-test-5.db"
        const val DB4 = "migratie-test-4.db"
        const val DB = "migratie-test.db"
    }
}
