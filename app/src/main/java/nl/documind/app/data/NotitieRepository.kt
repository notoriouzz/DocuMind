package nl.documind.app.data

import kotlinx.coroutines.flow.Flow
import nl.documind.app.data.db.BladwijzerEntity
import nl.documind.app.data.db.DocuMindDatabase
import nl.documind.app.data.db.MarkeerwoordEntity
import nl.documind.app.data.db.NotitieEntity

/** Kleuren om woorden te markeren (half doorzichtig, zodat de tekst leesbaar blijft). */
enum class Markeerkleur(val argb: Long) {
    GEEL(0x66FFD600),
    GROEN(0x5566BB6A),
    BLAUW(0x5542A5F5),
    ROZE(0x55F06292),
}

/** Bladwijzers, notities en eigen markeerwoorden per document. */
class NotitieRepository(db: DocuMindDatabase) {
    private val dao = db.notitieDao()

    fun volgBladwijzers(documentId: Long): Flow<List<BladwijzerEntity>> = dao.volgBladwijzers(documentId)
    fun volgNotities(documentId: Long): Flow<List<NotitieEntity>> = dao.volgNotities(documentId)
    fun volgMarkeerwoorden(documentId: Long): Flow<List<MarkeerwoordEntity>> = dao.volgMarkeerwoorden(documentId)

    suspend fun zetBladwijzer(documentId: Long, paginaNr: Int, aan: Boolean) {
        if (aan) dao.voegBladwijzerToe(BladwijzerEntity(documentId, paginaNr, System.currentTimeMillis()))
        else dao.verwijderBladwijzer(documentId, paginaNr)
    }

    /** Nieuwe notitie; geeft het id terug (0 als de tekst leeg was). */
    suspend fun voegNotitieToe(documentId: Long, paginaNr: Int, tekst: String): Long {
        if (tekst.isBlank()) return 0
        val nu = System.currentTimeMillis()
        return dao.voegNotitieToe(NotitieEntity(documentId = documentId, paginaNr = paginaNr, tekst = tekst.trim(), aangemaaktOp = nu, gewijzigdOp = nu))
    }

    suspend fun werkNotitieBij(id: Long, tekst: String) {
        if (tekst.isBlank()) dao.verwijderNotitie(id) else dao.werkNotitieBij(id, tekst.trim(), System.currentTimeMillis())
    }

    suspend fun verwijderNotitie(id: Long) = dao.verwijderNotitie(id)

    suspend fun voegMarkeerwoordToe(documentId: Long, woord: String, kleur: Markeerkleur, doorAi: Boolean = false) {
        val schoon = woord.trim()
        if (schoon.length < 2) return
        dao.voegMarkeerwoordToe(MarkeerwoordEntity(documentId = documentId, woord = schoon, kleur = kleur.argb, doorAi = doorAi))
    }

    suspend fun verwijderMarkeerwoord(id: Long) = dao.verwijderMarkeerwoord(id)
    suspend fun wisAiMarkeerwoorden(documentId: Long) = dao.wisAiMarkeerwoorden(documentId)
}
