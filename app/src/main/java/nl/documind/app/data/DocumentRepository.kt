package nl.documind.app.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import nl.documind.app.data.db.DocuMindDatabase
import nl.documind.app.data.db.DocumentEntity
import nl.documind.app.data.db.DocumentTagEntity
import nl.documind.app.data.db.MapEntity
import nl.documind.app.data.db.TagEntity

/** Er bestaat al een map met die naam. */
class NaamBestaatAlException : Exception("Naam bestaat al")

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

    /** Inhoudsopgave van een document (leeg als er geen koppen herkend zijn). */
    fun volgKoppen(documentId: Long): Flow<List<nl.documind.app.data.db.KopEntity>> = db.structuurDao().volgKoppen(documentId)

    /** Documenten waarvan de tekst nog (verder) gelezen moet worden. */
    suspend fun nogTeVerwerken(): List<Long> = documenten.nogTeVerwerken()

    /** Opgeslagen tekst van één pagina (null als die nog niet gelezen is). */
    suspend fun paginaTekst(documentId: Long, paginaNr: Int): String? = db.paginaDao().pagina(documentId, paginaNr)?.tekst

    /** Alle klaar-documenten opnieuw laten indelen (inhoudsopgave + tekststukken). */
    suspend fun allesOpnieuwIndelen(): Int = documenten.allesOpnieuwIndelen()

    /** Zet een (mislukt) document terug op "wacht", zodat de achtergrondtaak het opnieuw probeert. */
    suspend fun opnieuwLezen(id: Long) {
        val doc = documenten.haal(id) ?: return
        documenten.zetVerwerking(id, nl.documind.app.data.db.VerwerkStatus.WACHT.name, doc.verwerktePaginas)
    }
    fun volgTotaleGrootte(): Flow<Long> = documenten.volgTotaleGrootte()

    /** Alle documenten met hun mapnaam en tags; werkt zich vanzelf bij. */
    fun volgWeergaven(): Flow<List<DocumentWeergave>> = combine(
        documenten.volgAlle(), mappen.volgAlle(), tags.volgAlle(), tags.volgKoppelingen()
    ) { docs, alleMappen, alleTags, koppelingen ->
        val mapNaam = alleMappen.associate { it.id to it.naam }
        val tagOpId = alleTags.associateBy { it.id }
        val tagsPerDocument = koppelingen.groupBy({ it.documentId }, { tagOpId[it.tagId] })
            .mapValues { (_, lijst) -> lijst.filterNotNull().sortedBy { it.naam.lowercase() } }
        docs.map { DocumentWeergave(it, it.mapId?.let(mapNaam::get), tagsPerDocument[it.id].orEmpty()) }
    }

    suspend fun hernoem(id: Long, titel: String) = documenten.zetTitel(id, titel.trim())
    suspend fun zetFavoriet(id: Long, favoriet: Boolean) = documenten.zetFavoriet(id, favoriet)
    suspend fun verplaatsNaarMap(id: Long, mapId: Long?) = documenten.zetMap(id, mapId)
    /** [geopend] false = alleen de plek (voorlezen); het document telt dan niet als net geopend. */
    suspend fun bewaarLeespositie(id: Long, pagina: Int, geopend: Boolean = true) =
        documenten.zetLeespositie(id, pagina, if (geopend) System.currentTimeMillis() else null)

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

    /** @throws NaamBestaatAlException als er al een map met deze naam is (hoofdletters tellen niet). */
    suspend fun maakMap(naam: String): Long {
        val schoon = naam.trim()
        if (mappen.zoekOpNaam(schoon) != null) throw NaamBestaatAlException()
        return mappen.voegToe(MapEntity(naam = schoon, aangemaaktOp = System.currentTimeMillis()))
    }

    /** @throws NaamBestaatAlException als een andere map al zo heet (hoofdletters tellen niet). */
    suspend fun hernoemMap(id: Long, naam: String) {
        val schoon = naam.trim()
        val bestaande = mappen.zoekOpNaam(schoon)
        if (bestaande != null && bestaande.id != id) throw NaamBestaatAlException()
        mappen.zetNaam(id, schoon)
    }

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
