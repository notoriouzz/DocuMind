package nl.documind.app.data

import nl.documind.app.data.db.DocuMindDatabase
import nl.documind.app.data.db.Zoektreffer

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

/** Zoeken in de inhoud van de documenten (zoekindex FTS4). */
class ZoekRepository(db: DocuMindDatabase) {
    private val dao = db.zoekDao()

    /** Hoogstens [MAX_TREFFERS] pagina's, zodat de lijst snel blijft. */
    suspend fun zoek(invoer: String): List<Zoektreffer> =
        ZoekVraag.bouw(invoer)?.let { dao.zoek(it, MAX_TREFFERS) } ?: emptyList()

    suspend fun paginasMetTreffer(documentId: Long, invoer: String): List<Int> =
        ZoekVraag.bouw(invoer)?.let { dao.paginasMetTreffer(documentId, it) } ?: emptyList()

    companion object {
        const val MAX_TREFFERS = 300
    }
}
