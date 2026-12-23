package nl.documind.app.study

import nl.documind.app.data.db.KaartjeEntity

/**
 * Kaartjes uitwisselen met Quizlet via het klembord. Quizlet heeft geen koppeling voor andere apps meer (gecontroleerd 23-12-2026),
 * wel Import en Export met tekst: één kaartje per regel, met een tab tussen vraag en antwoord.
 */
object Quizlet {
    private val WIT = Regex("""\s+""")

    fun schrijf(kaartjes: List<KaartjeEntity>): String =
        kaartjes.joinToString("\n") { it.vraag.replace(WIT, " ").trim() + "\t" + it.antwoord.replace(WIT, " ").trim() }

    /**
     * Een regel zonder tab hoort bij het antwoord erboven.
     * shortcut: een vraag van meer regels komt zo deels bij het vorige antwoord; oplossen als iemand er last van heeft.
     */
    fun lees(tekst: String): List<KaartjeEntity> =
        tekst.lines().fold(mutableListOf<Pair<String, String>>()) { al, regel ->
            if ('\t' in regel) al += regel.substringBefore('\t') to regel.substringAfter('\t')
            else if (regel.isNotBlank() && al.isNotEmpty()) al[al.lastIndex] = al.last().let { (v, a) -> v to "$a\n$regel" }
            al
        }.filter { (v, a) -> v.isNotBlank() && a.isNotBlank() }.map { (v, a) -> Kaartjes.eigen(v, a) }
}
