package nl.documind.app.rag

import nl.documind.app.ai.Gesprekregels.antwoordIn
import nl.documind.app.ai.Taal

/** Een bron onder een antwoord: document en pagina's (0-based), voor de knop naar de viewer. */
data class Bron(val documentId: Long, val paginaVan: Int, val paginaTot: Int)

/**
 * Vraag over de documenten (de "AG" van RAG): de gevonden fragmenten gaan genummerd mee in het bericht aan het model,
 * het model verwijst ernaar met [1], [2] …, en de app maakt daar paginaverwijzingen van.
 */
object Bronvraag {

    /** Eerste versie (5.3), bewaard om mee te vergelijken in de kwaliteitstest. */
    const val SYSTEEM_OUD = "Je bent DocuMind en beantwoordt vragen over de documenten van de gebruiker. " +
        "Gebruik alleen de genummerde fragmenten die je krijgt, geen eigen kennis. " +
        "Zet na elke bewering het nummer van het fragment waar het staat, bijvoorbeeld [1] of [2]. " +
        "Staat het antwoord niet in de fragmenten, zeg dan eerlijk: \"Dat staat niet in de gevonden fragmenten.\" " +
        "Antwoord in het Nederlands, duidelijk en niet langer dan nodig."

    /** Tweede versie (5.5, eerste meting): lang letterlijk citeren. Goed maar traag; bewaard voor de kwaliteitstest. */
    const val SYSTEEM_CITAAT = "Je bent DocuMind en beantwoordt vragen over de documenten van de gebruiker. " +
        "Gebruik uitsluitend de genummerde fragmenten, geen eigen kennis. " +
        "Zoek de zin die de vraag beantwoordt en neem die letterlijk over tussen aanhalingstekens, met het nummer erachter, bijvoorbeeld [1]. " +
        "Leg daarna in één of twee zinnen uit wat het betekent. Verander geen begrippen: noem iemand alleen adviseur of bevoegd gezag als de tekst dat zegt. " +
        "Staat het antwoord niet in de fragmenten, antwoord dan alleen: \"Dat staat niet in de gevonden fragmenten.\" " +
        "Antwoord in het Nederlands."

    /**
     * Instructie (5.5): eerst kort het antwoord, dan alleen het stukje tekst waar het staat (letterlijk, met nummer).
     * Zo blijft het model dicht bij de tekst en verandert het geen rollen (adviseur ↔ bevoegd gezag), en het blijft vlot.
     */
    const val SYSTEEM = "Je bent DocuMind en beantwoordt vragen over de documenten van de gebruiker. " +
        "Gebruik uitsluitend de genummerde fragmenten, geen eigen kennis. " +
        "Geef eerst in één of twee zinnen het antwoord. Zet daaronder het stukje tekst waar het staat, letterlijk en kort " +
        "(hooguit twee zinnen), tussen aanhalingstekens met het nummer erachter, bijvoorbeeld [1]. " +
        "Gebruik dezelfde begrippen als de tekst: noem iemand alleen adviseur of bevoegd gezag als de tekst dat zegt. " +
        "Herhaal jezelf niet. Staat het antwoord niet in de fragmenten, antwoord dan alleen: \"Dat staat niet in de gevonden fragmenten.\" " +
        "Antwoord in het Nederlands."

    /** [SYSTEEM] voor een antwoord in een andere taal; het citaat blijft in de taal van het document. */
    fun systeem(taal: String?): String = if (taal == Taal.NEDERLANDS) SYSTEEM else
        "You are DocuMind and you answer questions about the user's documents. " +
            "Use only the numbered fragments, not your own knowledge. The fragments may be in another language than the question. " +
            "First give the answer in one or two sentences. Below it, put the piece of text where it says so, copied literally and short " +
            "(at most two sentences), in quotation marks with the number after it, for example [1]. " +
            "Do not repeat yourself. If the answer is not in the fragments, only say that it is not in the fragments that were found. " + antwoordIn(taal)

    /** Doorpraten over een samenvatting: vrijer, want "leg dat uit" of "maak het korter" heeft geen citaat nodig. */
    fun systeemSamenvatting(taal: String?): String = if (taal == Taal.NEDERLANDS)
        "Je bent DocuMind en praat met de gebruiker over één document. Je krijgt de samenvatting en genummerde fragmenten uit dat document. " +
            "Gebruik alleen die tekst, geen eigen kennis, en neem namen, getallen en datums precies over. " +
            "Zet het nummer van het fragment achter wat je eruit haalt, bijvoorbeeld [1]. " +
            "Staat het antwoord er niet in, zeg dat dan. Antwoord in het Nederlands, duidelijk en niet langer dan nodig."
        else "You are DocuMind and you talk with the user about one document. You get the summary and numbered fragments of that document. " +
            "Use only that text, not your own knowledge, and copy names, numbers and dates exactly. The document may be in another language than the question. " +
            "Put the number of the fragment after what you take from it, for example [1]. " +
            "If the answer is not in there, say so. Answer clearly and no longer than needed. " + antwoordIn(taal)

    /**
     * Instructie voor een vraag over één pagina (6.6). De tekst gaat altijd mee naast de afbeelding: kleine letters leest het
     * model uit het beeld alleen verkeerd ("hoogstens twee" in plaats van veertien, gemeten 12-12-2026).
     */
    const val SYSTEEM_PAGINA = "Je bent DocuMind. Je krijgt één pagina uit een document: als afbeelding en als uitgelezen tekst. " +
        "Beantwoord de vraag alleen met wat op deze pagina staat, geen eigen kennis. Neem namen en getallen precies over uit de tekst. " +
        "Gebruik de afbeelding voor tabellen, figuren, foto's en de indeling van de pagina. " +
        "Staat het antwoord er niet, antwoord dan alleen: \"Dat staat niet op deze pagina.\" Antwoord kort en in het Nederlands."

    fun systeemPagina(taal: String?): String = if (taal == Taal.NEDERLANDS) SYSTEEM_PAGINA else
        "You are DocuMind. You get one page of a document: as an image and as extracted text. " +
            "Answer the question only with what is on this page, not your own knowledge. Copy names and numbers exactly from the text. " +
            "Use the image for tables, figures, photos and the layout of the page. " +
            "If the answer is not there, only say that it is not on this page. Keep it short. " + antwoordIn(taal)

    /** Meer tekst past niet op een gewone pagina; zo blijft er altijd ruimte voor het antwoord. */
    private const val MAX_PAGINATEKST = 8000

    fun paginaBericht(vraag: String, tekst: String, taal: String? = Taal.NEDERLANDS): String {
        val nl = taal == Taal.NEDERLANDS
        if (tekst.isBlank()) return vraag.trim()
        return "${if (nl) "Tekst van deze pagina" else "Text of this page"}:\n${tekst.trim().take(MAX_PAGINATEKST)}\n\n" + vraagregel(vraag, taal)
    }

    /** De vraag; in een andere taal dan het Nederlands staat de antwoordtaal er nog eens bij: een klein model let vooral op het einde. */
    private fun vraagregel(vraag: String, taal: String?): String =
        if (taal == Taal.NEDERLANDS) "Vraag: ${vraag.trim()}" else "Question: ${vraag.trim()}\n\n(${antwoordIn(taal)})"

    /** Lage temperatuur: het model formuleert voorspelbaar en dicht bij de tekst. */
    const val TEMPERATUUR = 0.1

    /** Het bericht aan het model: genummerde fragmenten met titel, pagina en kop, en daarna de vraag. [samenvatting] = waar het gesprek mee begon. */
    fun bericht(vraag: String, fragmenten: List<Fragment>, taal: String? = Taal.NEDERLANDS, samenvatting: String? = null): String = buildString {
        val nl = taal == Taal.NEDERLANDS
        if (samenvatting != null) append(if (nl) "Samenvatting van het document:\n" else "Summary of the document:\n").append(samenvatting.trim()).append("\n\n")
        append(if (nl) "Fragmenten:\n" else "Fragments:\n")
        fragmenten.forEachIndexed { i, f ->
            append("\n[").append(i + 1).append("] ").append(f.titel).append(", ").append(paginaLabel(f.paginaVan, f.paginaTot))
            if (f.context.isNotBlank()) append(" (").append(f.context).append(')')
            append('\n').append(f.tekst.trim()).append('\n')
        }
        append('\n').append(vraagregel(vraag, taal))
        // Anders zet het model er een lap tekst in de taal van het document achter
        if (nl && Taal.herken(fragmenten.joinToString("\n") { it.tekst }) !in listOf(null, Taal.NEDERLANDS)) append("\n\n(De tekst is in een andere taal. Geef alleen het antwoord, in het Nederlands, met het nummer erachter en zonder citaat.)")
    }

    /** "p. 12" of "p. 12–13" (paginanummers zoals de gebruiker ze ziet: 1-based). */
    fun paginaLabel(van: Int, tot: Int): String = if (tot > van) "p. ${van + 1}–${tot + 1}" else "p. ${van + 1}"

    /** Bronnen opslaan in het bericht: "documentId:van:tot" gescheiden door ";", in de volgorde [1], [2] … */
    fun bewaar(bronnen: List<Bron>): String =
        bronnen.joinToString(";") { "${it.documentId}:${it.paginaVan}:${it.paginaTot}" }

    fun lees(bronnen: String): List<Bron> =
        bronnen.split(';').mapNotNull { deel ->
            val d = deel.split(':')
            if (d.size != 3) null else runCatching { Bron(d[0].toLong(), d[1].toInt(), d[2].toInt()) }.getOrNull()
        }

    /** Welke bronnummers (1-based) het antwoord echt noemt, zoals [1], [2, 3] of [1][3]. */
    fun genoemd(antwoord: String): Set<Int> =
        Regex("\\[(\\d+(?:\\s*[,;]\\s*\\d+)*)]").findAll(antwoord)
            .flatMap { m -> m.groupValues[1].split(Regex("\\s*[,;]\\s*")).mapNotNull { it.toIntOrNull() } }
            .toSet()

    /** [1] → (p. 12) in de tekst die de gebruiker ziet; onbekende nummers blijven staan. */
    fun metPaginas(antwoord: String, bronnen: List<Bron>): String =
        Regex("\\[(\\d+(?:\\s*[,;]\\s*\\d+)*)]").replace(antwoord) { m ->
            val labels = m.groupValues[1].split(Regex("\\s*[,;]\\s*")).mapNotNull { it.toIntOrNull() }
                .mapNotNull { n -> bronnen.getOrNull(n - 1)?.let { paginaLabel(it.paginaVan, it.paginaTot) } }
                .distinct()
            if (labels.isEmpty()) m.value else "(" + labels.joinToString(", ") + ")"
        }
}
