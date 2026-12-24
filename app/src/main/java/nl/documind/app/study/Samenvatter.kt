package nl.documind.app.study

import android.util.Log
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.takeWhile
import nl.documind.app.ai.LlmEngine
import nl.documind.app.ai.Taal
import nl.documind.app.data.db.DocuMindDatabase
import nl.documind.app.data.db.SamenvattingDeel
import nl.documind.app.data.db.SamenvattingEntity
import nl.documind.app.data.db.SamenvattingRegel
import nl.documind.app.data.db.StukEntity
import nl.documind.app.rag.Bronvraag

/** Een stuk tekst dat in één keer door het model gaat. */
data class Deel(val paginaVan: Int, val paginaTot: Int, val tekst: String)

/** Een hoofdstuk (of gekozen pagina's) met zijn delen. */
data class Hoofdstuk(val titel: String, val delen: List<Deel>) {
    val paginaVan get() = delen.first().paginaVan
    val paginaTot get() = delen.maxOf { it.paginaTot }
}

/** Waar een samenvatting over gaat: aangevinkte hoofdstukken (plek in de lijst) of pagina's (0-based). */
sealed interface Keuze {
    data class Hoofdstukken(val nummers: List<Int>) : Keuze
    data class Paginas(val van: Int, val tot: Int) : Keuze

    /** Zoals het in de database staat: "h4,5" of "p0-9". */
    fun alsTekst(): String = when (this) {
        is Hoofdstukken -> "h" + nummers.joinToString(",")
        is Paginas -> "p$van-$tot"
    }

    companion object {
        fun lees(tekst: String): Keuze =
            if (tekst.startsWith("h")) Hoofdstukken(tekst.drop(1).split(",").map { it.toInt() })
            else tekst.drop(1).split("-").let { (van, tot) -> Paginas(van.toInt(), tot.toInt()) }
    }
}

/** Verdeelt een document in hoofdstukken en delen die het model in één keer goed kan lezen. */
object Samenvatplan {
    /** Gemeten (SamenvatKwaliteitTest): bij 14.000 tekens maakt het model kapotte woorden, bij 6.000 niet. */
    const val MAX_TEKENS = 7_000
    /** Meer "hoofdstukken" dan dit (bijv. alleen losse artikelen)? Dan zijn pagina's kiezen overzichtelijker. */
    const val MAX_HOOFDSTUKKEN = 40
    /** Vanaf meer delen dan dit wordt een onderdeel verder verdeeld. */
    const val GROOT = 24
    /** Tussen een onderdeel en een hoofdstuk daarbinnen: "Nota van toelichting › Hoofdstuk 1". */
    const val PIJL = " › "

    /** De hoofdstukken van een document; leeg als de app er geen onderscheid in kan maken. */
    fun hoofdstukken(stukken: List<StukEntity>): List<Hoofdstuk> {
        // Op de bovenste kop; heeft het hele document er maar één ("Boek 1"), dan op de kop daaronder
        for (diepte in 1..3) {
            val groepen = opeenvolgend(stukken) { it.context.split(PIJL).take(diepte).joinToString(PIJL) }
            if (groepen.size > MAX_HOOFDSTUKKEN) break
            if (groepen.size >= 2) return knipOpKop(groepen.flatMap { (kop, s) -> splits(kop.substringAfterLast(PIJL), s) })
                .map { (kop, s) -> Hoofdstuk(kop, delen(s)) }
        }
        return emptyList()
    }

    /** Hoe vaak het model aan de beurt is: elk deel, elk hoofdstuk met meer delen, en bij meer hoofdstukken het geheel. */
    fun stappen(plan: List<Hoofdstuk>): Int =
        plan.sumOf { h -> h.delen.size + if (h.delen.size > 1) 1 else 0 } + if (plan.size > 1) 1 else 0

    /** Een heel groot onderdeel (zoals een toelichting) verder verdelen op de hoofdstukken die erin staan. */
    private fun splits(titel: String, stukken: List<StukEntity>): List<Pair<String, List<StukEntity>>> {
        if (delen(stukken).size <= GROOT) return listOf(titel to stukken)
        return opeenvolgend(stukken) { s ->
            val h = s.context.split(PIJL).firstOrNull { it.startsWith("Hoofdstuk ") || it.startsWith("Chapter ") }
            if (h == null || h == titel) titel else titel + PIJL + h
        }
    }

    /** Een stuk kan beginnen met het staartje van het vorige hoofdstuk: dat hoort dáár. */
    private fun knipOpKop(groepen: List<Pair<String, List<StukEntity>>>): List<Pair<String, List<StukEntity>>> {
        val uit = mutableListOf<Pair<String, List<StukEntity>>>()
        for ((kop, stukken) in groepen) {
            val eerste = stukken.first()
            val knip = eerste.tekst.indexOf(kop.substringAfterLast(PIJL).removeSuffix("…"), ignoreCase = true)
            val vorige = uit.lastOrNull()
            if (vorige == null || kop.isEmpty() || knip <= 0) uit += kop to stukken
            else {
                uit[uit.lastIndex] = vorige.first to vorige.second + eerste.copy(tekst = eerste.tekst.take(knip).trim(), context = vorige.second.last().context, paginaTot = eerste.paginaVan)
                uit += kop to listOf(eerste.copy(tekst = eerste.tekst.drop(knip))) + stukken.drop(1)
            }
        }
        return uit
    }

    fun delen(stukken: List<StukEntity>): List<Deel> =
        inPorties(stukken) { it.tekst.length + it.context.length + 4 }.map { p ->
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
    fun isPunt(regel: String) = regel.trimStart().let { it.startsWith("- ") || it.startsWith("* ") || it.startsWith("• ") }

    /** Alles tot en met punt [max]. Het model houdt zich niet altijd aan het gevraagde aantal en valt dan in herhaling. */
    fun kap(tekst: String, max: Int): String {
        var n = 0
        return tekst.lines().takeWhile { !isPunt(it) || ++n <= max }.joinToString("\n").trim()
    }

    private val GENUMMERD = Regex("""^(.*\b(?:Hoofdstuk|Chapter)) (\d+[a-z]?)\b.*$""")

    /** Voorstel voor de naam: "Hoofdstuk 4 Bevoegd gezag", "Hoofdstuk 4, 5 en 8", "Hoofdstuk 4–10" of "Pagina 3–10". */
    fun naam(keuze: Keuze, hoofdstukken: List<Hoofdstuk>): String = when (keuze) {
        is Keuze.Paginas -> Taal.scherm("Pagina", "Page") + " ${keuze.van + 1}" + if (keuze.van == keuze.tot) "" else "–${keuze.tot + 1}"
        is Keuze.Hoofdstukken -> {
            val titels = keuze.nummers.mapNotNull { hoofdstukken.getOrNull(it)?.titel }.map { it.ifEmpty { BEGIN } }
            val nummers = titels.mapNotNull { GENUMMERD.matchEntire(it)?.destructured }
            when {
                titels.isEmpty() -> ""
                titels.size == 1 -> omgekeerd(titels[0])
                titels.size == hoofdstukken.size -> Taal.scherm("Hele document", "Whole document")
                nummers.size == titels.size && nummers.distinctBy { it.component1() }.size == 1 -> {
                    val n = nummers.map { it.component2() }
                    omgekeerd(nummers[0].component1() + " " + if (n.size <= 4) n.dropLast(1).joinToString(", ") + Taal.scherm(" en ", " and ") + n.last() else "${n.first()}–${n.last()}")
                }
                else -> omgekeerd(titels[0]) + Taal.scherm(" en ${titels.size - 1} meer", " and ${titels.size - 1} more")
            }
        }
    }

    /** "Nota › Hoofdstuk 4 Geld…" → "Hoofdstuk 4 Geld (Nota)": het belangrijkste vooraan, dat blijft zichtbaar als er weinig plek is. */
    fun omgekeerd(titel: String): String {
        val kort = titel.substringAfterLast(PIJL).removeSuffix("…")
        return if (PIJL in titel) "$kort (${titel.substringBeforeLast(PIJL)})" else kort
    }

    /** Tekst vóór de eerste kop. */
    val BEGIN: String get() = Taal.scherm("Begin", "Beginning")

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
 * Vat gekozen hoofdstukken of pagina's samen in lagen (6.1): eerst elk deel, daarvan een samenvatting per
 * hoofdstuk, en daarvan één korte samenvatting van het geheel. Elke stap wordt meteen bewaard:
 * afgebroken = de volgende keer verder waar het was.
 */
class Samenvatter(private val db: DocuMindDatabase, private val llm: LlmEngine) {
    private val dao = db.samenvattingDao()

    fun volgAlle(): Flow<List<SamenvattingRegel>> = dao.volgAlle()
    fun volg(id: Long): Flow<SamenvattingRegel?> = dao.volg(id)
    fun volgDelen(id: Long): Flow<List<SamenvattingDeel>> = dao.volgDelen(id)
    suspend fun naam(id: Long): String? = dao.haal(id)?.naam
    suspend fun hernoem(id: Long, naam: String) = dao.hernoem(id, naam.trim())
    suspend fun verwijder(id: Long) = dao.verwijder(id)

    suspend fun hoofdstukken(documentId: Long): List<Hoofdstuk> = Samenvatplan.hoofdstukken(db.structuurDao().stukken(documentId))

    /** Wat er voor [keuze] samengevat wordt. */
    suspend fun plan(documentId: Long, keuze: Keuze): List<Hoofdstuk> = when (keuze) {
        is Keuze.Hoofdstukken -> hoofdstukken(documentId).filterIndexed { i, _ -> i in keuze.nummers }
        is Keuze.Paginas -> db.structuurDao().paginas(documentId, keuze.van, keuze.tot - keuze.van + 1)
            .filter { it.paginaNr <= keuze.tot && it.tekst.isNotBlank() }
            .map { StukEntity(documentId = documentId, volgorde = it.paginaNr, paginaVan = it.paginaNr, paginaTot = it.paginaNr, context = "", tekst = it.tekst) }
            .let { if (it.isEmpty()) emptyList() else listOf(Hoofdstuk("", Samenvatplan.delen(it))) }
    }

    /** Alles, op hoofdstukken als die herkend zijn. */
    suspend fun heleDocument(documentId: Long, aantalPaginas: Int): Keuze =
        hoofdstukken(documentId).let { if (it.isEmpty()) Keuze.Paginas(0, aantalPaginas - 1) else Keuze.Hoofdstukken(it.indices.toList()) }

    suspend fun maakAan(documentId: Long, keuze: Keuze, naam: String): Long {
        val plan = plan(documentId, keuze)
        check(plan.isNotEmpty()) { Taal.scherm("Er staat geen tekst op deze pagina's.", "There is no text on these pages.") }
        return dao.voegToe(
            SamenvattingEntity(
                documentId = documentId, naam = naam.trim(), keuze = keuze.alsTekst(),
                paginaVan = plan.first().paginaVan, paginaTot = plan.maxOf { it.paginaTot }, aangemaaktOp = System.currentTimeMillis(),
            )
        )
    }

    suspend fun maak(id: Long, voortgang: suspend (klaar: Int, totaal: Int) -> Unit) {
        val samenvatting = dao.haal(id) ?: return
        val titel = db.documentDao().haal(samenvatting.documentId)?.titel ?: return
        val plan = plan(samenvatting.documentId, Keuze.lees(samenvatting.keuze))
        check(plan.isNotEmpty()) { Taal.scherm("Er is geen tekst om samen te vatten.", "There is no text to summarise.") }
        val totaal = Samenvatplan.stappen(plan)
        // Eén taal voor het hele document, ook als er ergens een alinea in een andere taal staat
        val o = opdrachten(Taal.herken(plan.joinToString("\n") { h -> h.delen.joinToString("\n") { it.tekst.take(1000) } }))
        // Is het document sinds de vorige keer anders ingedeeld? Dan klopt het oude niet meer en begint het opnieuw.
        var bestaand = dao.delen(id).associateBy { it.laag to it.volgorde }
        if (!past(plan, bestaand)) { dao.wisDelen(id); bestaand = emptyMap() }

        var stap = 0
        voortgang(0, totaal)
        /** Bewaarde samenvatting, of een nieuwe van het model. */
        suspend fun neem(laag: Int, volgorde: Int, hoofdstuk: Int, kop: String, van: Int, tot: Int, tekst: suspend () -> String): String {
            val uit = bestaand[laag to volgorde]?.tekst ?: tekst().also {
                dao.bewaar(SamenvattingDeel(id, laag, volgorde, hoofdstuk, kop, van, tot, it))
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
                neem(HOOFDSTUK, h, h, kop, enig.paginaVan, enig.paginaTot) { vraag(o, o.deel, "$titel, $naam", enig.tekst) }
            } else {
                val delen = hoofdstuk.delen.map { d ->
                    neem(DEEL_LAAG, deelNr++, h, "", d.paginaVan, d.paginaTot) { vraag(o, o.deel, "$titel, $naam", d.tekst) }
                }
                neem(HOOFDSTUK, h, h, kop, hoofdstuk.paginaVan, hoofdstuk.paginaTot) { voegSamen(o, o.hoofdstuk, "$titel, $naam", delen) }
            }
            naam to tekst
        }
        // Bij meer hoofdstukken ook het geheel; anders ís de samenvatting van dat ene hoofdstuk het geheel
        if (plan.size > 1) neem(GEHEEL, 0, 0, "", plan.first().paginaVan, plan.maxOf { it.paginaTot }) {
            voegSamen(o, o.geheel, titel, perHoofdstuk.map { (naam, tekst) -> "$naam:\n$tekst" })
        }
        dao.isKlaar(id)
    }

    /** Horen de bewaarde delen bij deze indeling? (zelfde pagina's per hoofdstuk en deel) */
    private fun past(plan: List<Hoofdstuk>, bestaand: Map<Pair<Int, Int>, SamenvattingDeel>): Boolean {
        val delen = plan.filter { it.delen.size > 1 }.flatMap { it.delen }
        return bestaand.values.all { s ->
            when (s.laag) {
                HOOFDSTUK -> plan.getOrNull(s.volgorde)?.let { it.paginaVan == s.paginaVan && it.paginaTot == s.paginaTot } == true
                DEEL_LAAG -> delen.getOrNull(s.volgorde)?.let { it.paginaVan == s.paginaVan && it.paginaTot == s.paginaTot } == true
                else -> plan.size > 1
            }
        }
    }

    /** Samenvattingen samenvatten; te veel voor één keer? Dan eerst in porties. */
    private suspend fun voegSamen(o: Opdrachten, opdracht: String, naam: String, teksten: List<String>): String {
        var huidig = teksten
        while (true) {
            val porties = Samenvatplan.inPorties(huidig) { it.length + 2 }
            if (porties.size == 1) return vraag(o, opdracht, naam, huidig.joinToString("\n\n"))
            huidig = porties.map { vraag(o, o.hoofdstuk, naam, it.joinToString("\n\n")) }
        }
    }

    private suspend fun vraag(o: Opdrachten, opdracht: String, naam: String, tekst: String): String {
        val start = System.currentTimeMillis()
        val uit = StringBuilder()
        llm.antwoord(o.bericht(opdracht, naam, tekst), systeem = o.systeem, temperatuur = TEMPERATUUR)
            .takeWhile { uit.append(it); Samenvatplan.punten(uit.lines()) <= MAX_PUNTEN } // genoeg punten: het model stopt meteen
            .collect { }
        val antwoord = Samenvatplan.kap(uit.toString(), MAX_PUNTEN)
        check(antwoord.isNotEmpty()) { Taal.scherm("Het model gaf geen samenvatting terug.", "The model did not return a summary.") }
        Log.i(TAG, "${tekst.length} → ${antwoord.length} tekens in ${System.currentTimeMillis() - start} ms")
        return antwoord
    }

    /** De tekst boven aan de samenvatting ("In het kort"); null zolang hij niet klaar is. */
    suspend fun kort(id: Long): String? {
        if (dao.haal(id)?.klaar != true) return null
        val delen = dao.delen(id)
        return (delen.firstOrNull { it.laag == GEHEEL } ?: delen.singleOrNull { it.laag == HOOFDSTUK })?.tekst
    }

    suspend fun haal(id: Long): SamenvattingEntity? = dao.haal(id)

    /** Wat het model te horen krijgt, in de taal van het document. */
    class Opdrachten(val systeem: String, val deel: String, val hoofdstuk: String, val geheel: String, private val onderwerp: String, private val tekst: String) {
        fun bericht(opdracht: String, naam: String, tekst: String) = "$opdracht\n\n$onderwerp: $naam\n\n${this.tekst}:\n$tekst"
    }

    companion object {
        private const val TAG = "DocuMindSamenvatten"
        const val GEHEEL = 0
        const val HOOFDSTUK = 1
        const val DEEL_LAAG = 2

        const val TEMPERATUUR = 0.1
        const val MAX_PUNTEN = 6
        /** [taal] = de taal van het document; de samenvatting komt in dezelfde taal. */
        fun opdrachten(taal: String?): Opdrachten {
            if (taal == Taal.NEDERLANDS) return NEDERLANDS
            val in_ = if (taal == null) "the same language as the text" else Taal.naam(taal)
            return Opdrachten(
                systeem = "You summarize texts for someone who has to learn them. Use only the given text, not your own knowledge. " +
                    "Copy terms, names, numbers and deadlines exactly. Write in plain, clear $in_, in complete sentences that read well. " +
                    "Start with the summary right away, without an introduction or closing, and do not repeat yourself.",
                deel = "Summarize this text in 3 to 5 points, in $in_. Only mention what matters most. " +
                    "Write each point as one complete sentence of at most 30 words, on its own line starting with \"- \".",
                hoofdstuk = "Below are summaries of consecutive parts. Turn them into one summary, in $in_, that covers the beginning, the middle and the end: " +
                    "first one sentence that says what it is about, then the 4 to 6 most important points. Each point is one complete sentence of at most 30 words, on its own line starting with \"- \".",
                geheel = "Below are summaries per chapter of one document. Write a short summary of the whole, in $in_: " +
                    "first 2 or 3 sentences that say what it is about, then the 5 most important points. Each point is one complete sentence of at most 30 words, on its own line starting with \"- \".",
                onderwerp = "Subject", tekst = "Text",
            )
        }

        private val NEDERLANDS = Opdrachten(
            systeem = "Je vat teksten samen voor iemand die ze moet leren. Gebruik alleen de gegeven tekst, geen eigen kennis. " +
                "Neem begrippen, namen, getallen en termijnen precies over. Schrijf in gewoon, duidelijk Nederlands, in volledige en goed lopende zinnen. " +
                "Begin meteen met de samenvatting, zonder inleiding of afsluiting, en herhaal jezelf niet.",
            deel = "Vat deze tekst samen in 3 tot 5 punten. Noem alleen het belangrijkste. " +
                "Schrijf elk punt als één volledige zin van hoogstens 30 woorden, op een eigen regel die begint met \"- \".",
            hoofdstuk = "Hieronder staan samenvattingen van opeenvolgende delen. Maak er één samenvatting van die het begin, het midden én het einde dekt: " +
                "eerst één zin die zegt waar het over gaat, daarna de 4 tot 6 belangrijkste punten. Elk punt is één volledige zin van hoogstens 30 woorden, op een eigen regel die begint met \"- \".",
            geheel = "Hieronder staan samenvattingen per hoofdstuk uit één document. Schrijf een korte samenvatting van het geheel: " +
                "eerst 2 of 3 zinnen die zeggen waar het over gaat, daarna de 5 belangrijkste punten. Elk punt is één volledige zin van hoogstens 30 woorden, op een eigen regel die begint met \"- \".",
            onderwerp = "Onderwerp", tekst = "Tekst",
        )
    }
}
