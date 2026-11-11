package nl.documind.app.data.db

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * De database van DocuMind (één bestand in de app-privé map: documind.db).
 *
 * Verander je later een tabel, dan gaat [version] omhoog en schrijven we een migratie,
 * zodat bestaande gegevens bewaard blijven. Room bewaart elke versie in app/schemas/.
 */
@Database(
    entities = [DocumentEntity::class, MapEntity::class, TagEntity::class, DocumentTagEntity::class, PaginaEntity::class],
    version = 2,
    exportSchema = true,
    // Versie 2: tabel "paginas" + verwerkingsstatus per document. Room maakt deze omzetting zelf.
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class DocuMindDatabase : RoomDatabase() {
    abstract fun documentDao(): DocumentDao
    abstract fun paginaDao(): PaginaDao
    abstract fun mapDao(): MapDao
    abstract fun tagDao(): TagDao

    companion object {
        const val BESTANDSNAAM = "documind.db"

        fun maak(context: Context): DocuMindDatabase =
            Room.databaseBuilder(context, DocuMindDatabase::class.java, BESTANDSNAAM).build()
    }
}
