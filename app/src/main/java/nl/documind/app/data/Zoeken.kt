package nl.documind.app.data

import nl.documind.app.data.db.DocuMindDatabase
import nl.documind.app.data.db.Zoektreffer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** Zet wat de gebruiker typt om naar een veilige FTS-zoekvraag. */
object ZoekVraag {
    /**
     * "Omgevings  visie" → `"omgevings*" "visie*"` (FTS4: het sterretje staat binnen de aanhalingstekens)
     * - elk woord moet voorkomen (en), begin van een woord is genoeg (omgev → omgevingsvisie);
     * - leestekens worden spaties, zodat FTS-tekens als " - * : ( ) geen fouten geven;
     * - null als er niets te zoeken overblijft.
     */
    fun bouw(invoer: String): String? {
        val woorden = woorden(invoer)
        return if (woorden.isEmpty()) null else woorden.joinToString(" ") { "\"$it*\"" }
    }

    /** De losse zoekwoorden (kleine letters, zonder leestekens). */
    fun woorden(invoer: String): List<String> =
        invoer.lowercase()
            .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
            .split(' ')
            .filter { it.isNotBlank() }
            .take(MAX_WOORDEN)

    private const val MAX_WOORDEN = 8
}

/** Een document waarin gezocht woorden staan: de eerste pagina's en op [aantal] pagina's in totaal. */
data class ZoekGroep(val documentId: Long, val titel: String, val treffers: List<Zoektreffer>, val aantal: Int)

/** Wat zoeken nu nog mist: documenten die nog gelezen worden (of mislukt zijn), en stukken zonder betekenis-vector. */
data class NogTeLezen(val documenten: Int = 0, val stukken: Int = 0)

/** Zoeken in de inhoud van de documenten (zoekindex FTS4). */
class ZoekRepository(db: DocuMindDatabase) {
    private val dao = db.zoekDao()

    /** Alle documenten waar elk woord in staat, met van elk de eerste [PER_DOCUMENT] pagina's. */
    suspend fun zoek(invoer: String): List<ZoekGroep> {
        val vraag = ZoekVraag.bouw(invoer) ?: return emptyList()
        val aantal = dao.tel(vraag).associate { it.documentId to it.aantal }
        return dao.zoek(vraag, PER_DOCUMENT).groupBy { it.documentId }.map { (id, treffers) -> ZoekGroep(id, treffers.first().titel, treffers, aantal[id] ?: treffers.size) }
    }

    val nogTeLezen: Flow<NogTeLezen> = combine(db.documentDao().volgNietGelezen(), db.vectorDao().volgAantalStukken(), db.vectorDao().volgAantal()) { d, stukken, vectoren ->
        NogTeLezen(d, (stukken - vectoren).coerceAtLeast(0))
    }

    suspend fun paginasMetTreffer(documentId: Long, invoer: String): List<Int> =
        ZoekVraag.bouw(invoer)?.let { dao.paginasMetTreffer(documentId, it) } ?: emptyList()

    companion object {
        const val PER_DOCUMENT = 5
    }
}
