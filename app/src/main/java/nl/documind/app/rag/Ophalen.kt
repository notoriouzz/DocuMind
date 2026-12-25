package nl.documind.app.rag

import nl.documind.app.ai.Taal
import nl.documind.app.ai.ZoekModel
import nl.documind.app.data.db.DocuMindDatabase
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.ln

/** Een fragment uit een document dat bij de vraag past, met de plek waar het staat. */
data class Fragment(
    val documentId: Long,
    val titel: String,
    val paginaVan: Int,
    val paginaTot: Int,
    val context: String,
    val tekst: String,
    val score: Double,
)

/**
 * Vindt de stukken tekst die het best bij een vraag passen (de "R" van RAG).
 * Zoekt met de FTS-index op de stukken en rangschikt zelf met BM25 (de bekende zoekmachineformule):
 * zeldzame woorden tellen zwaarder, een woord in de kop (artikel/hoofdstuk) telt iets zwaarder,
 * en stukken die (bijna) alle zoekwoorden bevatten gaan voor.
 */
object Ophalen {

    /** Woorden die in bijna elke vraag staan en niets zeggen over de inhoud. */
    private val STOPWOORDEN = setOf(
        "de", "het", "een", "en", "van", "in", "is", "op", "te", "dat", "die", "voor", "met", "zijn", "er", "niet",
        "aan", "als", "om", "ook", "bij", "tot", "uit", "door", "over", "naar", "of", "maar", "dan", "dus", "wat",
        "wie", "waar", "wanneer", "hoe", "welke", "welk", "kan", "kun", "kunnen", "moet", "moeten", "mag", "mogen",
        "wordt", "worden", "werd", "was", "waren", "heeft", "hebben", "had", "ik", "je", "jij", "u", "we", "wij",
        "ze", "zij", "hij", "mij", "mijn", "jouw", "uw", "ons", "onze", "hun", "dit", "deze", "daar", "hier", "wel",
        "nog", "al", "geen", "meer", "veel", "zo", "zou", "zal", "zullen", "wil", "willen", "gaat", "gaan", "doen",
        "doet", "iets", "alle", "staat", "staan", "leg", "uitleg", "vertel", "noem", "graag", "volgens", "bedoeld",
        "eigenlijk", "precies", "welke", "geef", "gaat", "zegt", "zeggen", "document", "tekst",
        "the", "an", "and", "of", "for", "with", "are", "what", "who", "where", "when", "how", "which", "why", "does", "did", "must", "should",
        "can", "could", "may", "this", "that", "these", "those", "from", "about", "have", "has", "will", "would", "there", "not", "you", "your", "say", "says", "explain", "tell",
    )

    /** Zoekterm: een woord (begin van een woord is genoeg) of een vaste reeks zoals een artikelnummer "4 24". */
    data class Term(val fts: String, val gewicht: Double)

    /**
     * Zoektermen uit een vraag. "Wat zegt artikel 4.24 over vergunningen?" →
     * `"4 24"` (artikelnummer, zwaar), `"artikel*"`, `"vergunning*"` (meervoud "en" eraf).
     */
    fun termen(vraag: String): List<Term> {
        val uit = mutableListOf<Term>()
        // Nummers met punten (4.24, 10.3.2) als vaste reeks: de index splitst ze in losse getallen
        Regex("\\d+(?:\\.\\d+)+").findAll(vraag).forEach { m ->
            uit += Term("\"" + m.value.split('.').joinToString(" ") + "\"", 3.0)
        }
        val zonderNummers = vraag.replace(Regex("\\d+(?:\\.\\d+)+"), " ")
        zonderNummers.lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), " ").split(' ')
            .filter { it.isNotBlank() && it !in STOPWOORDEN && (it.length >= 3 || it.all(Char::isDigit)) }
            .distinct()
            .forEach { w -> uit += Term("\"" + stam(w) + "*\"", 1.0) }
        return uit.distinctBy { it.fts }.take(MAX_TERMEN)
    }

    /**
     * Eenvoudige "stam": bij woorden langer dan 5 letters zoeken we op ± de eerste 70% (minstens 5 letters).
     * Zo vindt "adviseert" ook "adviseur", en "vergunningen" ook "vergunning".
     */
    fun stam(woord: String): String =
        if (woord.length <= 5) woord else woord.take(maxOf(5, (woord.length * 0.7).toInt()))

    /** Komt een van de (woord)termen voor in de titel van een document? Bijv. "omgevingsbe*" in "Omgevingsbesluit stb-2018-290". */
    fun noemtTitel(termen: List<Term>, titel: String): Boolean {
        val t = titel.lowercase()
        return termen.any { term -> term.fts.endsWith("*\"") && term.fts.length > 8 && t.contains(term.fts.trim('"', '*')) }
    }

    /** FTS-vraag: minstens één van de termen (OF). */
    fun ftsVraag(termen: List<Term>): String = termen.joinToString(" OR ") { it.fts }

    /**
     * Score uit matchinfo('pcnalx') (32-bits getallen, volgorde van de letters):
     * p = aantal termen, c = kolommen (context, tekst), n = aantal stukken, a = gemiddelde lengte per kolom,
     * l = lengte van dit stuk per kolom, x = per term en kolom: (treffers hier, treffers overal, stukken met treffer).
     */
    fun score(info: IntArray, gewichten: List<Double>): Double {
        val p = info[0]; val c = info[1]; val n = info[2].coerceAtLeast(1)
        val a = IntArray(c) { info[3 + it] }
        val l = IntArray(c) { info[3 + c + it] }
        val x = 3 + 2 * c
        var totaal = 0.0
        var geraakt = 0
        for (t in 0 until p) {
            var tfGewogen = 0.0
            var df = 0
            for (k in 0 until c) {
                val basis = x + 3 * (t * c + k)
                val tf = info[basis]
                df = maxOf(df, info[basis + 2])
                if (tf == 0) continue
                val kolomGewicht = if (k == 0) KOP_GEWICHT else 1.0   // kolom 0 = kop-context
                val norm = 1 - B + B * (l[k].toDouble() / a[k].coerceAtLeast(1))
                tfGewogen += kolomGewicht * tf * (K1 + 1) / (tf + K1 * norm)
            }
            if (tfGewogen > 0) geraakt++
            val idf = ln(1 + (n - df + 0.5) / (df + 0.5))
            totaal += (gewichten.getOrNull(t) ?: 1.0) * idf * tfGewogen
        }
        // Stukken met (bijna) alle zoekwoorden gaan duidelijk voor: dekking telt kwadratisch
        val dekking = geraakt.toDouble() / p.coerceAtLeast(1)
        return totaal * dekking * dekking
    }

    /** matchinfo-blob → getallen (little-endian, zoals op Android). */
    fun getallen(blob: ByteArray): IntArray {
        val b = ByteBuffer.wrap(blob).order(ByteOrder.nativeOrder())
        return IntArray(blob.size / 4) { b.getInt() }
    }

    /** Een kop staat boven veel stukken; daarom telt een woord in de kop maar iets zwaarder dan in de tekst. */
    private const val KOP_GEWICHT = 1.2
    private const val K1 = 1.2
    private const val B = 0.75
    private const val MAX_TERMEN = 10
}

/**
 * Haalt de fragmenten op uit de database. Hybride (5.7): de woorden-ranglijst (BM25) en, als het zoekmodel er is,
 * een betekenis-ranglijst (vectoren) worden samengevoegd met Reciprocal Rank Fusion. Zonder zoekmodel: alleen BM25.
 */
class Ophaler(db: DocuMindDatabase, private val zoekModel: ZoekModel? = null) {
    private val dao = db.ophaalDao()
    private val vectorDao = db.vectorDao()
    private val structuur = db.structuurDao()

    /**
     * De best passende fragmenten voor [vraag], samen hoogstens [maxTekens] tekens (past in het geheugen van het model).
     * [documentId] = alleen in dat document zoeken; null = in alle documenten. [metBetekenis] = false: alleen op woorden (meten).
     */
    suspend fun fragmenten(
        vraag: String, documentId: Long? = null, maxTekens: Int = MAX_TEKENS, maxAantal: Int = MAX_FRAGMENTEN, metBetekenis: Boolean = true,
    ): List<Fragment> {
        val titels = dao.titels().associate { it.id to it.titel }
        if (documentId != null) heel(documentId, titels[documentId].orEmpty())?.let { return it }
        val woorden = woordenRang(vraag, documentId, titels)
        val betekenis = if (metBetekenis) betekenisRang(vraag, documentId) else emptyList()
        val besten: List<Pair<Long, Double>> =
            if (betekenis.isEmpty()) woorden.take(maxAantal * 2)
            else Vectoren.rrf(listOf(woorden.take(MAX_RANG).map { it.first }, betekenis)).take(maxAantal * 2)
        if (besten.isEmpty()) return emptyList()
        android.util.Log.d("DocuMindRAG", "Woorden: ${woorden.take(5).map { it.first }}, betekenis: ${betekenis.take(5)}")
        val stukken = dao.stukken(besten.map { it.first }).associateBy { it.id }
        val uit = mutableListOf<Fragment>()
        var tekens = 0
        for ((id, score) in besten) {
            val s = stukken[id] ?: continue
            if (uit.size >= maxAantal) break
            if (tekens + s.tekst.length > maxTekens && uit.isNotEmpty()) continue
            uit += Fragment(s.documentId, titels[s.documentId].orEmpty(), s.paginaVan, s.paginaTot, s.context, s.tekst.take(maxTekens), score)
            tekens += s.tekst.length
        }
        uit.forEach { android.util.Log.d("DocuMindRAG", "  %.3f  doc ${it.documentId} p. ${it.paginaVan + 1}  ${it.context.take(60)}".format(java.util.Locale.ROOT, it.score)) }
        return uit
    }

    /**
     * Een kort document (een brief) gaat in zijn geheel mee: dan valt er niets te zoeken, en maakt het niet uit of de vraag
     * in een andere taal is of alleen "wat moet ik doen?".
     */
    private suspend fun heel(documentId: Long, titel: String): List<Fragment>? {
        val stukken = structuur.stukken(documentId)
        if (stukken.isEmpty() || stukken.sumOf { it.tekst.length } > KORT) return null
        return stukken.map { Fragment(documentId, titel, it.paginaVan, it.paginaTot, it.context, it.tekst, 1.0) }
    }

    /** De taal van een document, zie [Taal.herken]. */
    suspend fun taal(documentId: Long): String? = Taal.herken(structuur.stukken(documentId).take(8).joinToString("\n") { it.tekst.take(500) })

    /** Met het zoekmodel mag de vraag in een andere taal zijn dan het document. */
    val zoektOpBetekenis: Boolean get() = zoekModel?.beschikbaar == true

    /** Woorden-ranglijst (BM25 via de FTS-index): (stuk-id, score), beste eerst. */
    private suspend fun woordenRang(vraag: String, documentId: Long?, titels: Map<Long, String>): List<Pair<Long, Double>> {
        val termen = Ophalen.termen(vraag)
        if (termen.isEmpty()) return emptyList()
        val fts = Ophalen.ftsVraag(termen)
        val treffers = runCatching {
            if (documentId == null) dao.treffers(fts, MAX_KANDIDATEN) else dao.treffersIn(fts, documentId, MAX_KANDIDATEN)
        }.getOrDefault(emptyList())
        android.util.Log.d("DocuMindRAG", "Zoekvraag: $fts (${treffers.size} kandidaten)")
        val gewichten = termen.map { it.gewicht }
        // Noemt de vraag de titel van een document ("… van het Omgevingsbesluit")? Dan gaat dat document voor.
        val genoemd = titels.filterValues { t -> Ophalen.noemtTitel(termen, t) }.keys
        return treffers
            .map { it.id to Ophalen.score(Ophalen.getallen(it.info), gewichten) * (if (it.documentId in genoemd) TITEL_BONUS else 1.0) }
            .sortedByDescending { it.second }
    }

    /**
     * Betekenis-ranglijst: stuk-id's op gelijkenis met de vraag, beste eerst; leeg zonder zoekmodel of vectoren.
     * shortcut: leest per vraag alle vectoren van de schijf (tientallen ms bij 3000 stukken), in porties zodat het geheugen niet volloopt.
     * Wordt dat merkbaar traag (vanaf ± 100 boeken), dan een echte vectorindex.
     */
    private suspend fun betekenisRang(vraag: String, documentId: Long?): List<Long> {
        val model = zoekModel?.takeIf { it.beschikbaar } ?: return emptyList()
        var portie = if (documentId == null) vectorDao.portie(-1, PORTIE) else vectorDao.van(documentId)
        if (portie.isEmpty()) return emptyList()
        val v = model.vraagVector(vraag) ?: return emptyList()
        var besten = emptyList<Pair<Long, Double>>()
        while (portie.isNotEmpty()) {
            besten = (besten + portie.map { it.stukId to Vectoren.gelijkenis(v, Vectoren.naarFloats(it.vector)) }).sortedByDescending { it.second }.take(MAX_RANG)
            portie = if (documentId == null) vectorDao.portie(portie.last().stukId, PORTIE) else emptyList()
        }
        return besten.map { it.first }
    }

    companion object {
        /** ± 12 000 tekens ≈ 4000 tokens: laat ruimte voor de vraag en een antwoord binnen 8192 tokens. */
        const val MAX_TEKENS = 12_000
        /** 3 fragmenten: in de kwaliteitstest (5.5) even goed als 5, maar sneller (minder tekst om te lezen). */
        const val MAX_FRAGMENTEN = 3
        /** Zoveel tekens (± 3 bladzijden) is niet meer dan drie fragmenten, dus even snel. */
        private const val KORT = 7_500
        /** Stukken uit een document waarvan de vraag de titel noemt, tellen dubbel. */
        private const val TITEL_BONUS = 2.0
        /** Alle treffers rangschikken (alleen id + matchinfo, dus licht), zodat het beste stuk er altijd bij is. */
        private const val MAX_KANDIDATEN = 20_000
        /** Zoveel plaatsen per ranglijst tellen mee bij het samenvoegen. */
        private const val MAX_RANG = 50
        private const val PORTIE = 2_000
    }
}
