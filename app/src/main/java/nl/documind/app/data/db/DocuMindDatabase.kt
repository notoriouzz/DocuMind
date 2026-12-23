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
    entities = [
        DocumentEntity::class, MapEntity::class, TagEntity::class, DocumentTagEntity::class,
        PaginaEntity::class, PaginaFts::class, KopEntity::class, StukEntity::class,
        BladwijzerEntity::class, NotitieEntity::class, MarkeerwoordEntity::class,
        GesprekEntity::class, BerichtEntity::class, StukFts::class, StukVectorEntity::class, SamenvattingEntity::class, SamenvattingDeel::class,
        StapelEntity::class, KaartjeEntity::class,
    ],
    version = 17,
    exportSchema = true,
    // Versie 2: tabel "paginas" + verwerkingsstatus per document. Room maakt deze omzetting zelf.
    // Versie 3: zoekindex "paginas_fts" (handmatige migratie [MIGRATIE_2_3]).
    // Versie 6: tabel "xp" voor de gamificatie (alleen een nieuwe tabel: Room doet het zelf).
    // Versie 7: tabellen "gesprekken" en "berichten" voor de AI-chat (ook alleen nieuwe tabellen).
    // Versie 8: zoekindex "stukken_fts" voor de AI (handmatige migratie [MIGRATIE_7_8]).
    // Versie 9: tabel "xp" weg (gamificatie verwijderd, besluit Tartaruzz 11-12-2026; migratie [MIGRATIE_8_9]).
    // Versie 10: tabel "stukvectoren" voor zoeken op betekenis (alleen een nieuwe tabel: Room doet het zelf).
    // Versie 11: tabel "samenvattingen" (ook alleen een nieuwe tabel).
    // Versie 12: samenvattingen met naam en keuze (migratie [MIGRATIE_11_12]).
    // Versie 13: tabellen "stapels" en "kaartjes" voor flashcards (alleen nieuwe tabellen).
    // Versie 14: laatste quizscore per stapel (alleen een nieuwe kolom).
    // Versie 15: markeerwoorden die de AI koos (alleen een nieuwe kolom).
    // Versie 16: gesprek over één pagina (alleen een nieuwe kolom).
    // Versie 17: stapels zonder document, AI-kleuren weg (migratie [MIGRATIE_16_17]).
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 5, to = 6), AutoMigration(from = 6, to = 7), AutoMigration(from = 9, to = 10), AutoMigration(from = 10, to = 11), AutoMigration(from = 12, to = 13), AutoMigration(from = 13, to = 14), AutoMigration(from = 14, to = 15), AutoMigration(from = 15, to = 16)],
)
abstract class DocuMindDatabase : RoomDatabase() {
    abstract fun documentDao(): DocumentDao
    abstract fun paginaDao(): PaginaDao
    abstract fun zoekDao(): ZoekDao
    abstract fun structuurDao(): StructuurDao
    abstract fun notitieDao(): NotitieDao
    abstract fun mapDao(): MapDao
    abstract fun tagDao(): TagDao
    abstract fun chatDao(): ChatDao
    abstract fun ophaalDao(): OphaalDao
    abstract fun vectorDao(): VectorDao
    abstract fun samenvattingDao(): SamenvattingDao
    abstract fun kaartjeDao(): KaartjeDao

    companion object {
        const val BESTANDSNAAM = "documind.db"

        fun maak(context: Context): DocuMindDatabase =
            Room.databaseBuilder(context, DocuMindDatabase::class.java, BESTANDSNAAM)
                .addMigrations(MIGRATIE_2_3, MIGRATIE_3_4, MIGRATIE_4_5, MIGRATIE_7_8, MIGRATIE_8_9, MIGRATIE_11_12, MIGRATIE_16_17)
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

        /**
         * Versie 3 → 4: tabellen "koppen" (inhoudsopgave) en "stukken" (tekst voor de AI).
         * Documenten die al klaar waren gaan terug naar STRUCTUUR, zodat de achtergrondtaak ze aanvult.
         */
        val MIGRATIE_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `koppen` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `documentId` INTEGER NOT NULL, `volgorde` INTEGER NOT NULL, `niveau` INTEGER NOT NULL, `titel` TEXT NOT NULL, `paginaNr` INTEGER NOT NULL, FOREIGN KEY(`documentId`) REFERENCES `documenten`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_koppen_documentId` ON `koppen` (`documentId`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `stukken` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `documentId` INTEGER NOT NULL, `volgorde` INTEGER NOT NULL, `paginaVan` INTEGER NOT NULL, `paginaTot` INTEGER NOT NULL, `context` TEXT NOT NULL, `tekst` TEXT NOT NULL, FOREIGN KEY(`documentId`) REFERENCES `documenten`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stukken_documentId` ON `stukken` (`documentId`)")
                db.execSQL("UPDATE `documenten` SET `verwerkStatus` = 'STRUCTUUR' WHERE `verwerkStatus` = 'KLAAR'")
            }
        }

        /** Versie 4 → 5: bladwijzers, notities en markeerwoorden. */
        /**
         * Versie 7 → 8: zoekindex op de tekststukken (SQL uit app/schemas/.../8.json), daarna één keer vullen.
         */
        val MIGRATIE_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE VIRTUAL TABLE IF NOT EXISTS `stukken_fts` USING FTS4(`context` TEXT NOT NULL, `tekst` TEXT NOT NULL, tokenize=unicode61 `remove_diacritics=1`, content=`stukken`)")
                db.execSQL("CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_stukken_fts_BEFORE_UPDATE BEFORE UPDATE ON `stukken` BEGIN DELETE FROM `stukken_fts` WHERE `docid`=OLD.`rowid`; END")
                db.execSQL("CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_stukken_fts_BEFORE_DELETE BEFORE DELETE ON `stukken` BEGIN DELETE FROM `stukken_fts` WHERE `docid`=OLD.`rowid`; END")
                db.execSQL("CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_stukken_fts_AFTER_UPDATE AFTER UPDATE ON `stukken` BEGIN INSERT INTO `stukken_fts`(`docid`, `context`, `tekst`) VALUES (NEW.`rowid`, NEW.`context`, NEW.`tekst`); END")
                db.execSQL("CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_stukken_fts_AFTER_INSERT AFTER INSERT ON `stukken` BEGIN INSERT INTO `stukken_fts`(`docid`, `context`, `tekst`) VALUES (NEW.`rowid`, NEW.`context`, NEW.`tekst`); END")
                db.execSQL("INSERT INTO `stukken_fts`(`stukken_fts`) VALUES('rebuild')")
            }
        }

        /** Versie 8 → 9: de gamificatie is verwijderd; de XP-tabel gaat weg. */
        val MIGRATIE_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `xp`")
            }
        }

        /** Versie 11 → 12: samenvattingen krijgen een naam en een eigen keuze (hoofdstukken of pagina's); versie 11 is nooit uitgebracht. */
        val MIGRATIE_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE `samenvattingen`")
                db.execSQL("CREATE TABLE IF NOT EXISTS `samenvattingen` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `documentId` INTEGER NOT NULL, `naam` TEXT NOT NULL, `keuze` TEXT NOT NULL, `paginaVan` INTEGER NOT NULL, `paginaTot` INTEGER NOT NULL, `klaar` INTEGER NOT NULL, `aangemaaktOp` INTEGER NOT NULL, FOREIGN KEY(`documentId`) REFERENCES `documenten`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_samenvattingen_documentId` ON `samenvattingen` (`documentId`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `samenvatting_delen` (`samenvattingId` INTEGER NOT NULL, `laag` INTEGER NOT NULL, `volgorde` INTEGER NOT NULL, `hoofdstuk` INTEGER NOT NULL, `titel` TEXT NOT NULL, `paginaVan` INTEGER NOT NULL, `paginaTot` INTEGER NOT NULL, `tekst` TEXT NOT NULL, PRIMARY KEY(`samenvattingId`, `laag`, `volgorde`), FOREIGN KEY(`samenvattingId`) REFERENCES `samenvattingen`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
            }
        }

        /** Versie 16 → 17: een stapel hoeft niet bij een document te horen; woorden die de AI kleurde worden gewone markeerwoorden. */
        val MIGRATIE_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE `stapels_nieuw` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `documentId` INTEGER, `naam` TEXT NOT NULL, `keuze` TEXT NOT NULL, `aangemaaktOp` INTEGER NOT NULL, `score` INTEGER, FOREIGN KEY(`documentId`) REFERENCES `documenten`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                db.execSQL("INSERT INTO `stapels_nieuw` (`id`, `documentId`, `naam`, `keuze`, `aangemaaktOp`, `score`) SELECT `id`, `documentId`, `naam`, `keuze`, `aangemaaktOp`, `score` FROM `stapels`")
                db.execSQL("DROP TABLE `stapels`") // de kaartjes blijven staan: Room zet verwijzingen pas na de migratie aan
                db.execSQL("ALTER TABLE `stapels_nieuw` RENAME TO `stapels`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_stapels_documentId` ON `stapels` (`documentId`)")
                db.execSQL("ALTER TABLE `markeerwoorden` DROP COLUMN `doorAi`")
            }
        }

        val MIGRATIE_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `bladwijzers` (`documentId` INTEGER NOT NULL, `paginaNr` INTEGER NOT NULL, `aangemaaktOp` INTEGER NOT NULL, PRIMARY KEY(`documentId`, `paginaNr`), FOREIGN KEY(`documentId`) REFERENCES `documenten`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                db.execSQL("CREATE TABLE IF NOT EXISTS `notities` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `documentId` INTEGER NOT NULL, `paginaNr` INTEGER NOT NULL, `tekst` TEXT NOT NULL, `aangemaaktOp` INTEGER NOT NULL, `gewijzigdOp` INTEGER NOT NULL, FOREIGN KEY(`documentId`) REFERENCES `documenten`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_notities_documentId` ON `notities` (`documentId`)")
                db.execSQL("CREATE TABLE IF NOT EXISTS `markeerwoorden` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `documentId` INTEGER NOT NULL, `woord` TEXT NOT NULL, `kleur` INTEGER NOT NULL, FOREIGN KEY(`documentId`) REFERENCES `documenten`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_markeerwoorden_documentId_woord` ON `markeerwoorden` (`documentId`, `woord`)")
            }
        }
    }
}
