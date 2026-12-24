package nl.documind.app.study

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import nl.documind.app.data.db.DocuMindDatabase
import nl.documind.app.data.db.KaartjeEntity
import nl.documind.app.data.db.KaartjeRegel
import nl.documind.app.data.db.StapelEntity
import nl.documind.app.data.db.StapelRegel
import nl.documind.app.rag.KopHerkenner

/**
 * Flashcards: zelf geschreven, uit [Quizlet], of uit vragen met antwoord die in het document staan, zie [uitDocument]. Bewust geen AI:
 * ± 1 op de 4 bedachte kaartjes klopte niet (gemeten 12-12-2026; code staat nog in tag v1.0.0).
 */
class Kaartjes(private val db: DocuMindDatabase, private val samenvatter: Samenvatter) {
    private val dao = db.kaartjeDao()

    /** "Nu" telt vanaf het moment dat een scherm gaat kijken. */
    fun volgStapels(): Flow<List<StapelRegel>> = flow { emitAll(dao.volgStapels(System.currentTimeMillis())) }
    fun volgStapel(id: Long): Flow<StapelRegel?> = flow { emitAll(dao.volgStapel(id, System.currentTimeMillis())) }
    fun volgKaartjes(id: Long): Flow<List<KaartjeEntity>> = dao.volgKaartjes(id)
    suspend fun hernoem(id: Long, naam: String) = dao.hernoem(id, naam.trim())
    suspend fun verwijder(id: Long) = dao.verwijder(id)
    suspend fun wijzigKaartje(id: Long, vraag: String, antwoord: String) = dao.wijzigTekst(id, vraag.trim(), antwoord.trim())
    suspend fun voegToe(stapelId: Long, vraag: String, antwoord: String) = dao.voegToe(listOf(eigen(vraag, antwoord).copy(stapelId = stapelId)))
    suspend fun verwijderKaartje(id: Long) = dao.verwijderKaartje(id)

    /** [stapelId] 0 = uit alle stapels. */
    suspend fun aanDeBeurt(stapelId: Long): List<KaartjeRegel> = dao.aanDeBeurt(stapelId, System.currentTimeMillis(), PER_KEER)
    suspend fun bewaarAntwoord(kaartje: KaartjeEntity) = dao.werkBij(kaartje)

    suspend fun bewaarScore(id: Long, score: Int) = dao.zetScore(id, score)

    /** Vragen met antwoord die al in het gekozen deel van het document staan, zie [uitDocument]. */
    suspend fun eigenVragen(documentId: Long, keuze: Keuze): List<KaartjeEntity> {
        val plan = samenvatter.plan(documentId, keuze)
        if (plan.isEmpty()) return emptyList()
        val van = plan.minOf { it.paginaVan }
        val tekst = kaal(plan.joinToString(" ") { h -> h.delen.joinToString(" ") { it.tekst } })
        // Op een pagina kan ook een stukje van een ander hoofdstuk staan: alleen wat echt in de keuze zit
        return uitDocument(db.structuurDao().paginas(documentId, van, plan.maxOf { it.paginaTot } - van + 1).map { it.paginaNr to it.tekst })
            .filter { kaal(it.vraag).take(40) in tekst }
    }

    /** [documentId] en [keuze] null = zelf geschreven of uit Quizlet. */
    suspend fun maakAan(documentId: Long?, keuze: Keuze?, naam: String, eigen: List<KaartjeEntity>): Long {
        val id = dao.voegStapelToe(StapelEntity(documentId = documentId, naam = naam.trim(), keuze = keuze?.alsTekst().orEmpty(), aangemaaktOp = System.currentTimeMillis()))
        dao.voegToe(eigen.map { it.copy(stapelId = id) })
        return id
    }

    companion object {
        /** Een kaartje dat niet uit een document komt. */
        fun eigen(vraag: String, antwoord: String) = KaartjeEntity(stapelId = 0, vraag = vraag.trim(), antwoord = antwoord.trim(), bronzin = "", paginaNr = KaartjeEntity.GEEN_PAGINA)

        /** Hoogstens zoveel kaartjes per oefenronde. */
        const val PER_KEER = 20
        /** "beslis- termijn" → "beslistermijn", maar "in- en uitvoer" blijft. */
        private val AFBREEKSTREEPJE = Regex("""(\p{L})-\s+(?!(?:en|of|and|or)\b)(\p{Ll})""")

        private val VRAAGNUMMER = Regex("""^(?:\d{1,2}[.)]|(?:Vraag|Question)(?:\s+\d{1,2})?\s*[.:)])\s+(?=\S)""")
        private val ANTWOORD = Regex("""^(?:Antwoord|Answer)(?:\s+\d{1,2})?\s*:\s*(?=\S)""")
        private val PAGINAREGEL = Regex("""^(?:(?:Pagina|Page)\s+)?\d+(?:\s+(?:van|of)\s+\d+)?$""")
        private const val MAX_REGELS = 8
        /** Een regel die korter is en niet op een punt eindigt, is na een zinseinde een nieuw kopje. */
        private const val KORTE_REGEL = 45

        /**
         * Controlevragen die de schrijver zelf in het document zette: een genummerde vraag met daaronder "Antwoord: …" of "Answer: …".
         * Die worden letterlijk overgenomen.
         */
        fun uitDocument(paginas: List<Pair<Int, String>>): List<KaartjeEntity> {
            val regels = paginas.flatMap { (nr, tekst) -> tekst.lines().map { nr to it.trim() } }.filter { (_, r) -> r.isNotEmpty() && !PAGINAREGEL.matches(r) }
            fun plak(stukken: List<String>) = stukken.joinToString("\n").replace(AFBREEKSTREEPJE, "$1$2").replace('\n', ' ').trim()
            return regels.indices.filter { ANTWOORD.containsMatchIn(regels[it].second) }.mapNotNull { a ->
                val v = (a - 1 downTo maxOf(0, a - MAX_REGELS)).firstOrNull { VRAAGNUMMER.containsMatchIn(regels[it].second) } ?: return@mapNotNull null
                val antwoord = mutableListOf(regels[a].second.replace(ANTWOORD, ""))
                for ((_, r) in regels.drop(a + 1).take(MAX_REGELS)) {
                    val zinKlaar = antwoord.last().trimEnd(')', '”', '"').lastOrNull()?.let { it in ".!?" } == true || antwoord.last().endsWith(".)")
                    val kopje = r.length < KORTE_REGEL && r.last() !in ".!?)"
                    if (zinKlaar && (kopje || VRAAGNUMMER.containsMatchIn(r) || KopHerkenner.herken(r) != null || r.first().isDigit() && r.contains(Regex("""^\d+\.\d""")))) break
                    antwoord += r
                }
                val vraag = plak(regels.subList(v, a).map { it.second }).replace(VRAAGNUMMER, "")
                KaartjeEntity(stapelId = 0, vraag = vraag, antwoord = plak(antwoord), bronzin = "", paginaNr = regels[v].first)
            }.distinctBy { kaal(it.vraag) }
        }

        /** Alleen letters en cijfers: regeleinden, afbreekstreepjes en aanhalingstekens tellen niet mee. */
        fun kaal(tekst: String): String = tekst.lowercase().filter { it.isLetterOrDigit() }
    }
}
