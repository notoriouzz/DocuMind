package nl.documind.app.study

import android.util.Log
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import nl.documind.app.ai.LlmEngine
import nl.documind.app.data.db.DocuMindDatabase
import nl.documind.app.data.db.KaartjeEntity
import nl.documind.app.data.db.KaartjeRegel
import nl.documind.app.data.db.StapelEntity
import nl.documind.app.data.db.StapelRegel

/**
 * Maakt flashcards van gekozen hoofdstukken of pagina's (6.2). Het model moet bij elk kaartje het begin van de
 * bronzin geven; staat dat niet echt in de tekst, dan gaat het kaartje weg. De hele zin haalt de app zelf uit
 * de tekst (dat scheelt het model veel schrijfwerk). Zo is elk kaartje na te lezen.
 */
class Kaartjes(private val db: DocuMindDatabase, private val llm: LlmEngine, private val samenvatter: Samenvatter) {
    private val dao = db.kaartjeDao()

    /** "Nu" telt vanaf het moment dat een scherm gaat kijken. */
    fun volgStapels(): Flow<List<StapelRegel>> = flow { emitAll(dao.volgStapels(System.currentTimeMillis())) }
    fun volgStapel(id: Long): Flow<StapelRegel?> = flow { emitAll(dao.volgStapel(id, System.currentTimeMillis())) }
    fun volgKaartjes(id: Long): Flow<List<KaartjeEntity>> = dao.volgKaartjes(id)
    suspend fun naam(id: Long): String? = dao.haal(id)?.naam
    suspend fun hernoem(id: Long, naam: String) = dao.hernoem(id, naam.trim())
    suspend fun verwijder(id: Long) = dao.verwijder(id)
    suspend fun wijzigKaartje(id: Long, vraag: String, antwoord: String) = dao.wijzigTekst(id, vraag.trim(), antwoord.trim())
    suspend fun verwijderKaartje(id: Long) = dao.verwijderKaartje(id)

    /** [stapelId] 0 = uit alle stapels. */
    suspend fun aanDeBeurt(stapelId: Long): List<KaartjeRegel> = dao.aanDeBeurt(stapelId, System.currentTimeMillis(), PER_KEER)
    suspend fun bewaarAntwoord(kaartje: KaartjeEntity) = dao.werkBij(kaartje)

    suspend fun maakAan(documentId: Long, keuze: Keuze, naam: String): Long {
        check(samenvatter.plan(documentId, keuze).isNotEmpty()) { "Er staat geen tekst op deze pagina's." }
        return dao.voegStapelToe(StapelEntity(documentId = documentId, naam = naam.trim(), keuze = keuze.alsTekst(), aangemaaktOp = System.currentTimeMillis()))
    }

    /** Elk deel van de tekst levert een paar kaartjes, die meteen bewaard worden; afgebroken = later verder bij het volgende deel. */
    suspend fun maak(id: Long, voortgang: suspend (klaar: Int, totaal: Int) -> Unit) {
        val stapel = dao.haal(id) ?: return
        val titel = db.documentDao().haal(stapel.documentId)?.titel ?: return
        val delen = samenvatter.plan(stapel.documentId, Keuze.lees(stapel.keuze)).flatMap { h -> h.delen.map { h.titel to it } }
        check(delen.isNotEmpty()) { "Er is geen tekst om kaartjes van te maken." }
        voortgang(stapel.delenKlaar.coerceAtMost(delen.size), delen.size)
        for (i in stapel.delenKlaar until delen.size) {
            val (hoofdstuk, deel) = delen[i]
            val start = System.currentTimeMillis()
            val antwoord = llm.antwoord(
                Samenvatter.bericht(OPDRACHT, if (hoofdstuk.isEmpty()) titel else "$titel, $hoofdstuk", deel.tekst),
                systeem = SYSTEEM, temperatuur = Samenvatter.TEMPERATUUR, patroon = PATROON,
            ).toList().joinToString("")
            val ruw = lees(antwoord)
            val paginas = db.structuurDao().paginas(stapel.documentId, deel.paginaVan, deel.paginaTot - deel.paginaVan + 1).map { it.paginaNr to kaal(it.tekst) }
            val goed = controleer(ruw, deel.tekst, dao.vragen(id).map(::kaal)).map { k ->
                // Loopt de zin door op de volgende pagina, dan telt waar hij begint
                val zin = kaal(k.bronzin)
                val pagina = listOf(2 * MIN_BRONZIN, MIN_BRONZIN).firstNotNullOfOrNull { n -> paginas.firstOrNull { zin.take(n) in it.second } }
                k.copy(stapelId = id, paginaNr = pagina?.first ?: deel.paginaVan)
            }
            dao.bewaarDeel(id, i + 1, goed)
            Log.i(TAG, "${deel.tekst.length} tekens → ${goed.size} van ${ruw.size} kaartjes goed in ${System.currentTimeMillis() - start} ms")
            voortgang(i + 1, delen.size)
        }
        dao.isKlaar(id)
    }

    companion object {
        private const val TAG = "DocuMindKaartjes"
        /** Hoogstens zoveel kaartjes per oefenronde. */
        const val PER_KEER = 20
        private const val MIN_BRONZIN = 15
        /** Een opsomming zonder punt kan eindeloos doorlopen. */
        private const val MAX_BRONZIN = 350
        private val ZINSEINDE = Regex("""[.!?](?=\s|$)|\n\s*\n""")
        /** "beslis- termijn" → "beslistermijn", maar "in- en uitvoer" blijft. */
        private val AFBREEKSTREEPJE = Regex("""(\p{L})-\s+(?!(?:en|of)\b)(\p{Ll})""")

        /** Alleen letters en cijfers: regeleinden, afbreekstreepjes en aanhalingstekens tellen niet mee. */
        fun kaal(tekst: String): String = tekst.lowercase().filter { it.isLetterOrDigit() }

        /** Alleen volledige kaartjes waarvan de bronzin echt in de tekst staat, en geen dubbele vragen. De bronzin wordt de hele zin. */
        fun controleer(ruw: List<KaartjeEntity>, tekst: String, bestaandeVragen: List<String>): List<KaartjeEntity> {
            val vragen = bestaandeVragen.toMutableSet()
            return ruw.mapNotNull { k ->
                val zin = heleZin(tekst, k.bronzin)
                if (zin != null && k.antwoord.isNotBlank() && kaal(k.vraag).isNotEmpty() && vragen.add(kaal(k.vraag))) k.copy(bronzin = zin) else null
            }
        }

        /** De zin uit [tekst] die met [begin] begint, letterlijk; null als dat begin er niet in staat. */
        fun heleZin(tekst: String, begin: String): String? {
            val gezocht = kaal(begin)
            if (gezocht.length < MIN_BRONZIN) return null
            val plekken = tekst.indices.filter { tekst[it].isLetterOrDigit() }
            val i = String(CharArray(plekken.size) { tekst[plekken[it]].lowercaseChar() }).indexOf(gezocht)
            if (i < 0) return null
            val van = plekken[i]
            val tot = plekken[i + gezocht.length - 1] + 1
            val einde = ZINSEINDE.find(tekst, tot)?.let { it.range.first + 1 } ?: tekst.length
            val zin = tekst.substring(van, einde).replace(AFBREEKSTREEPJE, "$1$2").replace(Regex("""\s+"""), " ").trim()
            return if (zin.length <= MAX_BRONZIN) zin else zin.take(MAX_BRONZIN).substringBeforeLast(' ') + "…"
        }

        /** Kaartjes uit het antwoord van het model, in de vorm van [PATROON]; een afgekapt laatste kaartje telt niet mee. */
        fun lees(antwoord: String): List<KaartjeEntity> =
            KAARTJE.findAll(antwoord).map { m ->
                val (vraag, tekst, bronzin) = m.destructured
                KaartjeEntity(stapelId = 0, vraag = vraag.trim(), antwoord = tekst.trim(), bronzin = bronzin.trim(), paginaNr = 0)
            }.toList()

        const val SYSTEEM = "Je maakt flashcards voor iemand die een tekst moet leren. Gebruik alleen de gegeven tekst, geen eigen kennis. Schrijf in gewoon, duidelijk Nederlands."
        const val OPDRACHT = "Maak 3 of 4 flashcards over de belangrijkste dingen in deze tekst: begrippen, regels, oorzaken, getallen of termijnen. Schrijf elk kaartje op drie regels:\n" +
            "V: een duidelijke vraag die je zonder de tekst kunt begrijpen\n" +
            "A: het antwoord, kort en precies, hoogstens 20 woorden\n" +
            "Z: de eerste 8 woorden van de zin waar het antwoord in staat, letterlijk overgenomen"
        /** Dwingt de vorm af: 3 of 4 kaartjes, en van de bronzin precies 8 woorden (de rest zoekt [heleZin] op). */
        const val PATROON = """(V: [^\n]+\nA: [^\n]+\nZ: [^ \n]+( [^ \n]+){7}\n){3,4}"""
        private val KAARTJE = Regex("""V: ([^\n]+)\nA: ([^\n]+)\nZ: ([^\n]+)\n""")
    }
}
