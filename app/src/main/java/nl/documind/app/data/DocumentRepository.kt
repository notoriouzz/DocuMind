package nl.documind.app.data

import kotlinx.coroutines.flow.Flow
import nl.documind.app.data.db.DocuMindDatabase
import nl.documind.app.data.db.DocumentEntity
import nl.documind.app.data.db.DocumentTagEntity
import nl.documind.app.data.db.MapEntity
import nl.documind.app.data.db.TagEntity

/**
 * Eén ingang voor alles rond documenten, mappen en tags.
 * Schermen (via hun ViewModel) praten met de repository, niet direct met de database.
 * Importeren gebeurt in [DocumentImporter].
 */
class DocumentRepository(private val db: DocuMindDatabase, private val opslag: DocumentOpslag) {

    private val documenten = db.documentDao()
    private val mappen = db.mapDao()
    private val tags = db.tagDao()

    // ---------- Documenten ----------
    fun volgDocumenten(): Flow<List<DocumentEntity>> = documenten.volgAlle()
    fun volgDocument(id: Long): Flow<DocumentEntity?> = documenten.volg(id)
    suspend fun haalDocument(id: Long): DocumentEntity? = documenten.haal(id)
    fun volgTotaleGrootte(): Flow<Long> = documenten.volgTotaleGrootte()

    suspend fun hernoem(id: Long, titel: String) = documenten.zetTitel(id, titel.trim())
    suspend fun zetFavoriet(id: Long, favoriet: Boolean) = documenten.zetFavoriet(id, favoriet)
    suspend fun verplaatsNaarMap(id: Long, mapId: Long?) = documenten.zetMap(id, mapId)
    suspend fun bewaarLeespositie(id: Long, pagina: Int) =
        documenten.zetLeespositie(id, pagina, System.currentTimeMillis())

    /** Het PDF-bestand van een document (in de app-privé map). */
    fun bestandVan(document: DocumentEntity): java.io.File = opslag.bestand(document.bestandspad)

    /** Verwijdert het document uit de database én het PDF-bestand. Kan niet ongedaan worden gemaakt. */
    suspend fun verwijderDocument(id: Long) {
        val document = documenten.haal(id) ?: return
        documenten.verwijder(document)
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { opslag.verwijder(document.bestandspad) }
    }

    // ---------- Mappen ----------
    fun volgMappen(): Flow<List<MapEntity>> = mappen.volgAlle()
    suspend fun maakMap(naam: String): Long =
        mappen.voegToe(MapEntity(naam = naam.trim(), aangemaaktOp = System.currentTimeMillis()))
    suspend fun hernoemMap(id: Long, naam: String) = mappen.zetNaam(id, naam.trim())
    suspend fun verwijderMap(id: Long) = mappen.verwijder(id)

    // ---------- Tags ----------
    fun volgTags(): Flow<List<TagEntity>> = tags.volgAlle()
    fun volgTagsVan(documentId: Long): Flow<List<TagEntity>> = tags.volgTagsVan(documentId)
    fun volgTagKoppelingen(): Flow<List<DocumentTagEntity>> = tags.volgKoppelingen()

    /** Voegt een tag toe aan een document; bestaat de tag nog niet, dan wordt hij gemaakt. */
    suspend fun voegTagToe(documentId: Long, naam: String) {
        val schoon = naam.trim()
        if (schoon.isEmpty()) return
        val tagId = tags.zoekOpNaam(schoon)?.id ?: tags.voegToe(TagEntity(naam = schoon))
        tags.koppel(DocumentTagEntity(documentId, tagId))
    }

    suspend fun verwijderTagVan(documentId: Long, tagId: Long) = tags.ontkoppel(documentId, tagId)
    suspend fun verwijderTag(tagId: Long) = tags.verwijder(tagId)
}
