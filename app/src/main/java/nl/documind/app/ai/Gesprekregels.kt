package nl.documind.app.ai

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight

object Gesprekregels {

    /** Vaste instructie voor de AI-chat; [taal] = de taal van het antwoord, zie [Taal.vanAntwoord]. */
    fun systeem(taal: String?): String =
        if (taal == Taal.NEDERLANDS) "Je bent DocuMind, een behulpzame assistent op de telefoon van de gebruiker. " +
            "Antwoord altijd in het Nederlands, duidelijk en niet langer dan nodig. Weet je iets niet zeker, zeg dat dan."
        else "You are DocuMind, a helpful assistant on the user's phone. " +
            "Answer clearly and no longer than needed. If you are not sure about something, say so. " + antwoordIn(taal)

    /** Laatste zin van een Engelse instructie: in welke taal het antwoord moet. */
    fun antwoordIn(taal: String?): String =
        if (taal == null) "Write your answer in the same language as the user's question." else "Write your answer in ${Taal.naam(taal)}."

    /**
     * Het model kan maar een beperkte hoeveelheid tekst overzien (± 8192 tokens, inclusief antwoord).
     * Daarom gaan alleen de laatste berichten mee, samen hoogstens [maxTekens]. Het gesprek begint altijd
     * met een vraag van de gebruiker (anders raakt het model in de war).
     */
    fun inkorten(eerder: List<ChatBericht>, maxTekens: Int = 6000): List<ChatBericht> {
        val uit = ArrayDeque<ChatBericht>()
        var totaal = 0
        for (b in eerder.asReversed()) {
            if (totaal + b.tekst.length > maxTekens) break
            uit.addFirst(b)
            totaal += b.tekst.length
        }
        while (uit.isNotEmpty() && !uit.first().vanGebruiker) uit.removeFirst()
        return uit.toList()
    }

    /**
     * Eenvoudige opmaak van het antwoord (het model schrijft "markdown"):
     * **vet**, *schuin*, opsommingen met * of - worden •, koppen (# …) worden vet, formules leesbaar ([formules]). De rest blijft gewone tekst.
     */
    fun opmaak(tekst: String): AnnotatedString = buildAnnotatedString {
        formules(tekst).lines().forEachIndexed { i, ruw ->
            if (i > 0) append('\n')
            var regel = ruw
            val kop = Regex("^\\s*#{1,6}\\s+").find(regel)
            if (kop != null) {
                pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                inline(regel.substring(kop.range.last + 1))
                pop()
                return@forEachIndexed
            }
            Regex("^(\\s*)[*-]\\s+").find(regel)?.let { m ->
                append(m.groupValues[1] + "• ")
                regel = regel.substring(m.range.last + 1)
            }
            inline(regel)
        }
    }

    // Tussen dollartekens zonder spatie aan de binnenkant en zonder cijfer erachter: "$5 en $10" is geld, geen formule
    private val FORMULE = Regex("""\$\$?(?=\S)([^$\n]{1,120}?)(?<=\S)\$\$?(?!\d)""")
    private val TEKENS = mapOf(
        "times" to "×", "cdot" to "·", "div" to "÷", "pm" to "±", "int" to "∫", "sum" to "∑", "sqrt" to "√", "infty" to "∞", "pi" to "π",
        "le" to "≤", "leq" to "≤", "ge" to "≥", "geq" to "≥", "ne" to "≠", "neq" to "≠", "approx" to "≈", "to" to "→", "rightarrow" to "→",
        "Delta" to "Δ", "alpha" to "α", "beta" to "β", "theta" to "θ",
    )

    /** Wiskunde in LaTeX, zoals `$dx \times dx$`, als gewone tekst: "dx × dx". Een onbekend teken houdt zijn naam. */
    private fun formules(tekst: String): String = FORMULE.replace(tekst) { m ->
        m.groupValues[1]
            .replace(Regex("""\\frac\{([^{}]*)\}\{([^{}]*)\}"""), "$1/$2")
            .replace(Regex("""\\([A-Za-z]+)""")) { TEKENS[it.groupValues[1]] ?: it.groupValues[1] }
            .replace("^2", "²").replace("^3", "³").replace(Regex("""[{}\\]"""), "")
    }

    private val VERWIJZING = Regex("\\s*\\[\\d+(?:\\s*[,;]\\s*\\d+)*]")

    /** De tekst om voor te lezen: zonder opmaaktekens en bronnummers, en elke regel een eigen zin. */
    fun voorTeLezen(tekst: String): String = tekst.lines()
        .map { opmaak(it.replace(VERWIJZING, "")).text.trim().removePrefix("• ") }
        .filter { it.isNotEmpty() }
        .joinToString("\n") { if (it.last() in ".!?:;") it else "$it." }

    /** **vet** en *schuin* binnen een regel. */
    private fun AnnotatedString.Builder.inline(regel: String) {
        var rest = regel
        val patroon = Regex("\\*\\*(.+?)\\*\\*|(?<![*\\w])\\*(?!\\s)(.+?)(?<!\\s)\\*(?![*\\w])")
        while (true) {
            val m = patroon.find(rest) ?: break
            append(rest.substring(0, m.range.first))
            val vet = m.groups[1]
            if (vet != null) {
                pushStyle(SpanStyle(fontWeight = FontWeight.Bold)); append(vet.value); pop()
            } else {
                pushStyle(SpanStyle(fontStyle = FontStyle.Italic)); append(m.groupValues[2]); pop()
            }
            rest = rest.substring(m.range.last + 1)
        }
        append(rest)
    }
}
