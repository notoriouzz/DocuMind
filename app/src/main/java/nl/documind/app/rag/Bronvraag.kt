package nl.documind.app.rag

/** Een bron onder een antwoord: document en pagina's (0-based), voor de knop naar de viewer. */
data class Bron(val documentId: Long, val paginaVan: Int, val paginaTot: Int)

/**
 * Vraag over de documenten (de "AG" van RAG): de gevonden fragmenten gaan genummerd mee in het bericht aan het model,
 * het model verwijst ernaar met [1], [2] …, en de app maakt daar paginaverwijzingen van.
 */
object Bronvraag {

    const val SYSTEEM = "Je bent DocuMind en beantwoordt vragen over de documenten van de gebruiker. " +
        "Gebruik alleen de genummerde fragmenten die je krijgt, geen eigen kennis. " +
        "Zet na elke bewering het nummer van het fragment waar het staat, bijvoorbeeld [1] of [2]. " +
        "Staat het antwoord niet in de fragmenten, zeg dan eerlijk: \"Dat staat niet in de gevonden fragmenten.\" " +
        "Antwoord in het Nederlands, duidelijk en niet langer dan nodig."

    /** Het bericht aan het model: genummerde fragmenten met titel, pagina en kop, en daarna de vraag. */
    fun bericht(vraag: String, fragmenten: List<Fragment>): String = buildString {
        append("Fragmenten:\n")
        fragmenten.forEachIndexed { i, f ->
            append("\n[").append(i + 1).append("] ").append(f.titel).append(", ").append(paginaLabel(f.paginaVan, f.paginaTot))
            if (f.context.isNotBlank()) append(" (").append(f.context).append(')')
            append('\n').append(f.tekst.trim()).append('\n')
        }
        append("\nVraag: ").append(vraag.trim())
    }

    /** "p. 12" of "p. 12–13" (paginanummers zoals de gebruiker ze ziet: 1-based). */
    fun paginaLabel(van: Int, tot: Int): String = if (tot > van) "p. ${van + 1}–${tot + 1}" else "p. ${van + 1}"

    /** Bronnen opslaan in het bericht: "documentId:van:tot" gescheiden door ";", in de volgorde [1], [2] … */
    fun bewaar(fragmenten: List<Fragment>): String =
        fragmenten.joinToString(";") { "${it.documentId}:${it.paginaVan}:${it.paginaTot}" }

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
