package nl.documind.app.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

// DAO = "Data Access Object": de vragen (queries) die de app aan de database stelt.
// Een Flow geeft automatisch een nieuwe lijst zodra de gegevens veranderen; het scherm volgt vanzelf.

@Dao
interface DocumentDao {
    @Query("SELECT * FROM documenten ORDER BY toegevoegdOp DESC")
    fun volgAlle(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documenten WHERE id = :id")
    fun volg(id: Long): Flow<DocumentEntity?>

    @Query("SELECT * FROM documenten WHERE id = :id")
    suspend fun haal(id: Long): DocumentEntity?

    @Query("SELECT * FROM documenten WHERE hash = :hash LIMIT 1")
    suspend fun zoekOpHash(hash: String): DocumentEntity?

    @Insert
    suspend fun voegToe(document: DocumentEntity): Long

    @Update
    suspend fun werkBij(document: DocumentEntity)

    @Delete
    suspend fun verwijder(document: DocumentEntity)

    @Query("UPDATE documenten SET titel = :titel WHERE id = :id")
    suspend fun zetTitel(id: Long, titel: String)

    @Query("UPDATE documenten SET favoriet = :favoriet WHERE id = :id")
    suspend fun zetFavoriet(id: Long, favoriet: Boolean)

    @Query("UPDATE documenten SET mapId = :mapId WHERE id = :id")
    suspend fun zetMap(id: Long, mapId: Long?)

    @Query("UPDATE documenten SET laatstePagina = :pagina, laatstGeopendOp = :tijd WHERE id = :id")
    suspend fun zetLeespositie(id: Long, pagina: Int, tijd: Long)

    @Query("SELECT COALESCE(SUM(grootteBytes), 0) FROM documenten")
    fun volgTotaleGrootte(): Flow<Long>

    @Query("UPDATE documenten SET verwerkStatus = :status, verwerktePaginas = :aantal WHERE id = :id")
    suspend fun zetVerwerking(id: Long, status: String, aantal: Int)

    /** Documenten die nog (verder) gelezen moeten worden. Mislukte (FOUT) niet automatisch opnieuw. */
    @Query("SELECT id FROM documenten WHERE verwerkStatus IN ('WACHT', 'BEZIG', 'OCR') ORDER BY toegevoegdOp")
    suspend fun nogTeVerwerken(): List<Long>
}

@Dao
interface PaginaDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun bewaar(paginas: List<PaginaEntity>)

    @Query("SELECT COUNT(*) FROM paginas WHERE documentId = :documentId")
    suspend fun aantal(documentId: Long): Int

    /** Hoogste opgeslagen paginanummer, of -1 als er nog niets is (om te hervatten). */
    @Query("SELECT COALESCE(MAX(paginaNr), -1) FROM paginas WHERE documentId = :documentId")
    suspend fun laatstePagina(documentId: Long): Int

    @Query("SELECT * FROM paginas WHERE documentId = :documentId AND paginaNr = :paginaNr")
    suspend fun pagina(documentId: Long, paginaNr: Int): PaginaEntity?

    @Query("SELECT paginaNr FROM paginas WHERE documentId = :documentId AND bron = 'LEEG' ORDER BY paginaNr")
    suspend fun legePaginas(documentId: Long): List<Int>
}

@Dao
interface MapDao {
    @Query("SELECT * FROM mappen ORDER BY naam COLLATE NOCASE")
    fun volgAlle(): Flow<List<MapEntity>>

    @Query("SELECT * FROM mappen WHERE naam = :naam COLLATE NOCASE LIMIT 1")
    suspend fun zoekOpNaam(naam: String): MapEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun voegToe(map: MapEntity): Long

    @Query("UPDATE mappen SET naam = :naam WHERE id = :id")
    suspend fun zetNaam(id: Long, naam: String)

    @Query("DELETE FROM mappen WHERE id = :id")
    suspend fun verwijder(id: Long)
}

@Dao
interface TagDao {
    @Query("SELECT * FROM tags ORDER BY naam COLLATE NOCASE")
    fun volgAlle(): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags WHERE naam = :naam COLLATE NOCASE LIMIT 1")
    suspend fun zoekOpNaam(naam: String): TagEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun voegToe(tag: TagEntity): Long

    @Query("DELETE FROM tags WHERE id = :id")
    suspend fun verwijder(id: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun koppel(koppeling: DocumentTagEntity)

    @Query("DELETE FROM document_tags WHERE documentId = :documentId AND tagId = :tagId")
    suspend fun ontkoppel(documentId: Long, tagId: Long)

    @Query("SELECT t.* FROM tags t JOIN document_tags dt ON dt.tagId = t.id WHERE dt.documentId = :documentId ORDER BY t.naam COLLATE NOCASE")
    fun volgTagsVan(documentId: Long): Flow<List<TagEntity>>

    /** Alle koppelingen; handig om de bibliotheek op tag te filteren. */
    @Query("SELECT * FROM document_tags")
    fun volgKoppelingen(): Flow<List<DocumentTagEntity>>
}
