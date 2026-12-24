package nl.documind.app.data

import kotlinx.coroutines.flow.Flow
import nl.documind.app.ai.ChatBericht
import nl.documind.app.ai.Taal
import nl.documind.app.data.db.BerichtEntity
import nl.documind.app.data.db.DocuMindDatabase
import nl.documind.app.data.db.GesprekEntity
import nl.documind.app.data.db.GesprekOverzicht

/** AI-gesprekken, lokaal bewaard (besluit Tartaruzz 11-11-2026). */
class ChatRepository(db: DocuMindDatabase) {
    private val dao = db.chatDao()

    fun volgGesprekken(): Flow<List<GesprekOverzicht>> = dao.volgGesprekken()
    fun volgGesprek(id: Long): Flow<GesprekEntity?> = dao.volgGesprek(id)
    fun volgBerichten(gesprekId: Long): Flow<List<BerichtEntity>> = dao.volgBerichten(gesprekId)

    /** Nieuw gesprek; de titel is het begin van de eerste vraag. */
    suspend fun nieuwGesprek(eersteVraag: String, metDocumenten: Boolean = false, documentId: Long? = null, pagina: Int? = null): Long {
        val nu = System.currentTimeMillis()
        return dao.voegGesprekToe(GesprekEntity(titel = titelVan(eersteVraag), aangemaaktOp = nu, gewijzigdOp = nu, metDocumenten = metDocumenten, documentId = documentId, pagina = pagina))
    }

    suspend fun voegToe(gesprekId: Long, vanGebruiker: Boolean, tekst: String, bronnen: String = ""): Long {
        val nu = System.currentTimeMillis()
        val id = dao.voegBerichtToe(BerichtEntity(gesprekId = gesprekId, vanGebruiker = vanGebruiker, tekst = tekst, tijd = nu, bronnen = bronnen))
        dao.raakAan(gesprekId, nu)
        return id
    }

    /** Alle berichten van een gesprek (met bronnen). */
    suspend fun berichten(gesprekId: Long): List<BerichtEntity> = dao.berichten(gesprekId)

    suspend fun gesprek(id: Long): GesprekEntity? = dao.gesprek(id)
    suspend fun gesprekOver(documentId: Long, samenvatting: String): Long? = dao.gesprekOver(documentId, samenvatting)

    /** Het gesprek tot nu toe, als invoer voor het model. */
    suspend fun geschiedenis(gesprekId: Long): List<ChatBericht> =
        dao.berichten(gesprekId).map { ChatBericht(it.vanGebruiker, it.tekst) }

    suspend fun hernoem(id: Long, titel: String) { if (titel.isNotBlank()) dao.zetTitel(id, titel.trim()) }

    suspend fun verwijder(id: Long) = dao.verwijderGesprek(id)

    companion object {
        /** Eerste regel van de vraag, hoogstens 50 tekens, afgebroken op een woord. */
        fun titelVan(vraag: String): String {
            val regel = vraag.trim().lineSequence().firstOrNull().orEmpty().replace(Regex("\\s+"), " ")
            if (regel.length <= 50) return regel.ifEmpty { Taal.scherm("Gesprek", "Chat") }
            val kort = regel.take(50)
            val spatie = kort.lastIndexOf(' ').takeIf { it > 20 } ?: 50
            return kort.take(spatie).trimEnd() + "…"
        }
    }
}
