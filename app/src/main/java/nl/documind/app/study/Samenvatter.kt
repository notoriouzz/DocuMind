package nl.documind.app.study

import android.util.Log
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.takeWhile
import nl.documind.app.ai.LlmEngine
import nl.documind.app.data.db.DocuMindDatabase
import nl.documind.app.data.db.SamenvattingEntity
import nl.documind.app.data.db.SamenvattingStand
import nl.documind.app.data.db.StukEntity
import nl.documind.app.rag.Bronvraag

/** Een stuk tekst dat in één keer door het model gaat. */
data class Deel(val paginaVan: Int, val paginaTot: Int, val tekst: String)

/** Een hoofdstuk (of blok pagina's) met zijn delen. */
data class Hoofdstuk(val titel: String, val delen: List<Deel>) {
    val paginaVan get() = delen.first().paginaVan
    val paginaTot get() = delen.last().paginaTot
}

/** Verdeelt een document in hoofdstukken en delen die het model in één keer kan lezen. */
object Samenvatplan {
    /** ± 4500 tokens: past met instructie en antwoord ruim binnen de 8192 van het model. */
    const val MAX_TEKENS = 14_000
    /** Meer "hoofdstukken" dan dit (bijv. alleen losse artikelen)? Dan is een indeling in blokken overzichtelijker. */
    const val MAX_HOOFDSTUKKEN = 40
    /** Vanaf meer delen dan dit wordt een onderdeel verder verdeeld. */
    const val GROOT = 12

    fun maak(stukken: List<StukEntity>): List<Hoofdstuk> {
        if (stukken.isEmpty()) return emptyList()
        // Op de bovenste kop; heeft het hele document er maar één ("Boek 1"), dan op de kop daaronder
        for (diepte in 1..3) {
            val groepen = opeenvolgend(stukken) { it.context.split(" › ").take(diepte).joinToString(" › ") }
            if (groepen.size in 2..MAX_HOOFDSTUKKEN) return groepen.flatMap { (kop, s) -> splits(kop.substringAfterLast(" › "), s) }
            if (groepen.size > MAX_HOOFDSTUKKEN) break
        }
        // Geen bruikbare koppen: elk deel is een eigen blok pagina's
        return delen(stukken).map { Hoofdstuk("", listOf(it)) }
    }

    /** Hoe vaak het model aan de beurt is: elk deel, elk hoofdstuk met meer delen, en het hele document. */
    fun stappen(plan: List<Hoofdstuk>): Int =
        plan.sumOf { h -> h.delen.size + if (h.delen.size > 1) 1 else 0 } + if (plan.size > 1) 1 else 0

    /** Een heel groot onderdeel (zoals een toelichting) verder verdelen op de hoofdstukken die erin staan. */
    private fun splits(titel: String, stukken: List<StukEntity>): List<Hoofdstuk> {
        val heel = Hoofdstuk(titel, delen(stukken))
        if (heel.delen.size <= GROOT) return listOf(heel)
        return opeenvolgend(stukken) { s ->
            val h = s.context.split(" › ").firstOrNull { it.startsWith("Hoofdstuk ") }
            if (h == null || h == titel) titel else "$titel › $h"
        }.map { (kop, s) -> Hoofdstuk(kop, delen(s)) }
    }

    private fun delen(stukken: List<StukEntity>): List<Deel> =
        inPorties(stukken, { it.tekst.length + it.context.length + 4 }).map { p ->
            Deel(p.first().paginaVan, p.maxOf { it.paginaTot }, p.joinToString("\n\n") { if (it.context.isEmpty()) it.tekst else "[${it.context}]\n${it.tekst}" })
        }

    /** Opeenvolgende onderdelen samen, zolang ze binnen [MAX_TEKENS] passen. */
    fun <T> inPorties(alles: List<T>, lengte: (T) -> Int): List<List<T>> {
        val uit = mutableListOf<MutableList<T>>()
        var totaal = 0
        for (x in alles) {
            if (uit.isEmpty() || totaal + lengte(x) > MAX_TEKENS) { uit += mutableListOf<T>(); totaal = 0 }
            uit.last() += x
            totaal += lengte(x)
        }
        return uit
    }

    fun punten(regels: List<String>): Int = regels.count(::isPunt)
    private fun isPunt(regel: String) = regel.trimStart().let { it.startsWith("- ") || it.startsWith("* ") || it.startsWith("• ") }

    /** Alles tot en met punt [max]. Het model houdt zich niet altijd aan het gevraagde aantal en valt dan in herhaling. */
    fun kap(tekst: String, max: Int): String {
        var n = 0
        return tekst.lines().takeWhile { !isPunt(it) || ++n <= max }.joinToString("\n").trim()
    }

    private fun opeenvolgend(stukken: List<StukEntity>, sleutel: (StukEntity) -> String): List<Pair<String, List<StukEntity>>> {
        val uit = mutableListOf<Pair<String, MutableList<StukEntity>>>()
        for (s in stukken) {
            val k = sleutel(s)
            if (uit.lastOrNull()?.first == k) uit.last().second += s else uit += k to mutableListOf(s)
        }
        return uit
    }
}

/**
 * Vat een document samen in lagen (6.1): eerst elk deel, daarvan een samenvatting per hoofdstuk,
 * en daarvan één korte samenvatting van het hele document. Elke stap wordt meteen bewaard:
 * afgebroken = de volgende keer verder waar het was.
 */
class Samenvatter(private val db: DocuMindDatabase, private val llm: LlmEngine) {
    private val dao = db.samenvattingDao()

    fun volg(documentId: Long): Flow<List<SamenvattingEntity>> = dao.volg(documentId)
    fun volgStand(): Flow<List<SamenvattingStand>> = dao.volgStand()
    suspend fun wis(documentId: Long) = dao.wis(documentId)
    suspend fun stappen(documentId: Long): Int = Samenvatplan.stappen(plan(documentId))

    private suspend fun plan(documentId: Long) = Samenvatplan.maak(db.structuurDao().stukken(documentId))

    suspend fun maak(documentId: Long, voortgang: suspend (klaar: Int, totaal: Int) -> Unit) {
        val titel = db.documentDao().haal(documentId)?.titel ?: return
        val plan = plan(documentId)
        check(plan.isNotEmpty()) { "Dit document heeft geen tekst om samen te vatten." }
        val totaal = Samenvatplan.stappen(plan)
        // Nieuwe indeling van het document sinds de vorige keer? Dan klopt het oude niet meer en begint het opnieuw.
        var bestaand = dao.van(documentId).associateBy { it.laag to it.volgorde }
        if (!past(plan, bestaand)) { dao.wis(documentId); bestaand = emptyMap() }

        var stap = 0
        voortgang(0, totaal)
        /** Bewaarde samenvatting, of een nieuwe van het model. */
        suspend fun neem(laag: Int, volgorde: Int, hoofdstuk: Int, kop: String, van: Int, tot: Int, tekst: suspend () -> String): String {
            val uit = bestaand[laag to volgorde]?.tekst ?: tekst().also {
                dao.bewaar(SamenvattingEntity(documentId, laag, volgorde, hoofdstuk, kop, van, tot, it))
            }
            voortgang(++stap, totaal)
            return uit
        }

        var deelNr = 0
        val perHoofdstuk = plan.mapIndexed { h, hoofdstuk ->
            val kop = hoofdstuk.titel
            val naam = kop.ifEmpty { Bronvraag.paginaLabel(hoofdstuk.paginaVan, hoofdstuk.paginaTot) }
            val enig = hoofdstuk.delen.singleOrNull()
            val tekst = if (enig != null) {
                neem(HOOFDSTUK, h, h, kop, enig.paginaVan, enig.paginaTot) { vraag(DEEL, "$titel, $naam", enig.tekst) }
            } else {
                val delen = hoofdstuk.delen.map { d ->
                    neem(DEEL_LAAG, deelNr++, h, "", d.paginaVan, d.paginaTot) { vraag(DEEL, "$titel, $naam", d.tekst) }
                }
                neem(HOOFDSTUK, h, h, kop, hoofdstuk.paginaVan, hoofdstuk.paginaTot) { voegSamen(HOOFDSTUK_OPDRACHT, "$titel, $naam", delen) }
            }
            naam to tekst
        }
        if (plan.size > 1) neem(DOCUMENT, 0, 0, titel, plan.first().paginaVan, plan.last().paginaTot) { voegSamen(DOCUMENT_OPDRACHT, titel, perHoofdstuk.map { (naam, tekst) -> "$naam:\n$tekst" }) }
        // Klein document: de enige samenvatting ís de samenvatting van het document
        else dao.bewaar(SamenvattingEntity(documentId, DOCUMENT, 0, 0, titel, plan[0].paginaVan, plan[0].paginaTot, perHoofdstuk[0].second))
    }

    /** Horen de bewaarde samenvattingen bij deze indeling? (zelfde pagina's per hoofdstuk en deel) */
    private fun past(plan: List<Hoofdstuk>, bestaand: Map<Pair<Int, Int>, SamenvattingEntity>): Boolean {
        val delen = plan.filter { it.delen.size > 1 }.flatMap { it.delen }
        return bestaand.values.all { s ->
            val (van, tot) = when (s.laag) {
                HOOFDSTUK -> plan.getOrNull(s.volgorde)?.let { it.paginaVan to it.paginaTot }
                DEEL_LAAG -> delen.getOrNull(s.volgorde)?.let { it.paginaVan to it.paginaTot }
                else -> plan.first().paginaVan to plan.last().paginaTot
            } ?: return false
            s.paginaVan == van && s.paginaTot == tot
        }
    }

    /** Samenvattingen samenvatten; te veel voor één keer? Dan eerst in porties. */
    private suspend fun voegSamen(opdracht: String, naam: String, teksten: List<String>): String {
        var huidig = teksten
        while (true) {
            val porties = Samenvatplan.inPorties(huidig) { it.length + 2 }
            if (porties.size == 1) return vraag(opdracht, naam, huidig.joinToString("\n\n"))
            huidig = porties.map { vraag(HOOFDSTUK_OPDRACHT, naam, it.joinToString("\n\n")) }
        }
    }

    private suspend fun vraag(opdracht: String, naam: String, tekst: String): String {
        val start = System.currentTimeMillis()
        val uit = StringBuilder()
        llm.antwoord("$opdracht\n\nOnderwerp: $naam\n\nTekst:\n$tekst", systeem = SYSTEEM, temperatuur = TEMPERATUUR)
            .takeWhile { uit.append(it); Samenvatplan.punten(uit.lines()) <= MAX_PUNTEN } // genoeg punten: het model stopt meteen
            .collect { }
        val antwoord = Samenvatplan.kap(uit.toString(), MAX_PUNTEN)
        check(antwoord.isNotEmpty()) { "Het model gaf geen samenvatting terug." }
        Log.i(TAG, "${tekst.length} → ${antwoord.length} tekens in ${System.currentTimeMillis() - start} ms")
        return antwoord
    }

    companion object {
        private const val TAG = "DocuMindSamenvatten"
        const val DOCUMENT = 0
        const val HOOFDSTUK = 1
        const val DEEL_LAAG = 2

        const val TEMPERATUUR = 0.1
        const val MAX_PUNTEN = 6
        const val SYSTEEM = "Je vat teksten samen voor iemand die ze moet leren. Gebruik alleen de gegeven tekst, geen eigen kennis. " +
            "Neem begrippen, namen, getallen en termijnen precies over. Schrijf in gewoon, duidelijk Nederlands. " +
            "Begin meteen met de samenvatting, zonder inleiding of afsluiting, en herhaal jezelf niet."
        private const val DEEL = "Vat deze tekst samen in 3 tot 5 korte punten van hoogstens 25 woorden. Noem alleen het belangrijkste, geen opsomming van losse gevallen. Zet elk punt op een eigen regel die begint met \"- \"."
        private const val HOOFDSTUK_OPDRACHT = "Hieronder staan samenvattingen van opeenvolgende delen. Maak er één samenvatting van: " +
            "eerst één zin die zegt waar het over gaat, daarna de 4 tot 6 belangrijkste punten van hoogstens 25 woorden, elk op een eigen regel die begint met \"- \"."
        private const val DOCUMENT_OPDRACHT = "Hieronder staan de samenvattingen per hoofdstuk van één document. Schrijf een korte samenvatting van het hele document: " +
            "eerst 2 of 3 zinnen die zeggen waar het document over gaat en voor wie het is, daarna de 5 belangrijkste punten van hoogstens 25 woorden, elk op een eigen regel die begint met \"- \"."
    }
}
