package nl.documind.app.data.db

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * De database van DocuMind (één bestand in de app-privé map: documind.db).
 *
 * Verander je later een tabel, dan gaat [version] omhoog en schrijven we een migratie,
 * zodat bestaande gegevens bewaard blijven. Room bewaart elke versie in app/schemas/.
 */
@Database(
    entities = [DocumentEntity::class, MapEntity::class, TagEntity::class, DocumentTagEntity::class, PaginaEntity::class, PaginaFts::class],
    version = 3,
    exportSchema = true,
    // Versie 2: tabel "paginas" + verwerkingsstatus per document. Room maakt deze omzetting zelf.
    // Versie 3: zoekindex "paginas_fts" (handmatige migratie [MIGRATIE_2_3]).
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class DocuMindDatabase : RoomDatabase() {
    abstract fun documentDao(): DocumentDao
    abstract fun paginaDao(): PaginaDao
    abstract fun zoekDao(): ZoekDao
    abstract fun mapDao(): MapDao
    abstract fun tagDao(): TagDao

    companion object {
        const val BESTANDSNAAM = "documind.db"

        fun maak(context: Context): DocuMindDatabase =
            Room.databaseBuilder(context, DocuMindDatabase::class.java, BESTANDSNAAM)
                .addMigrations(MIGRATIE_2_3)
                .build()

        /**
         * Versie 2 → 3: zoekindex op de paginatekst. SQL komt uit app/schemas/.../3.json (zoals Room hem verwacht).
         * Daarna wordt de index één keer gevuld met alle bestaande pagina's ("rebuild").
         */
        val MIGRATIE_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE VIRTUAL TABLE IF NOT EXISTS `paginas_fts` USING FTS4(`tekst` TEXT NOT NULL, tokenize=unicode61 `remove_diacritics=1`, content=`paginas`)")
                db.execSQL("CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_paginas_fts_BEFORE_UPDATE BEFORE UPDATE ON `paginas` BEGIN DELETE FROM `paginas_fts` WHERE `docid`=OLD.`rowid`; END")
                db.execSQL("CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_paginas_fts_BEFORE_DELETE BEFORE DELETE ON `paginas` BEGIN DELETE FROM `paginas_fts` WHERE `docid`=OLD.`rowid`; END")
                db.execSQL("CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_paginas_fts_AFTER_UPDATE AFTER UPDATE ON `paginas` BEGIN INSERT INTO `paginas_fts`(`docid`, `tekst`) VALUES (NEW.`rowid`, NEW.`tekst`); END")
                db.execSQL("CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_paginas_fts_AFTER_INSERT AFTER INSERT ON `paginas` BEGIN INSERT INTO `paginas_fts`(`docid`, `tekst`) VALUES (NEW.`rowid`, NEW.`tekst`); END")
                db.execSQL("INSERT INTO `paginas_fts`(`paginas_fts`) VALUES('rebuild')")
            }
        }
    }
}
