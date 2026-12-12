package nl.documind.app.study

import nl.documind.app.data.db.KaartjeEntity
import kotlin.math.abs
import kotlin.math.ln
import kotlin.random.Random

/** Eén meerkeuzevraag: het kaartje en de antwoorden in willekeurige volgorde. */
data class Quizvraag(val kaartje: KaartjeEntity, val opties: List<String>)

/**
 * Maakt een quiz (6.3) uit een stapel flashcards: de foute keuzes zijn antwoorden van andere kaartjes. Bewust zonder AI:
 * in een proef (12-12-2026) waren door het model verzonnen "foute" antwoorden te vaak toch goed.
 */
object Quizronde {
    const val PER_RONDE = 10
    private const val FOUTE = 3
    private const val MIN_FOUTE = 2
    /** Met minder kaartjes is er nooit een vraag te maken. */
    const val MIN_KAARTJES = MIN_FOUTE + 1
    /** Lijken twee antwoorden voor meer dan dit deel op elkaar, dan zou de foute keuze ook goed kunnen zijn. */
    private const val MAX_GELIJK = 0.34

    /** Vragen over [voor] (standaard de hele stapel), met foute keuzes uit [stapel]. Leeg als de stapel te klein is. */
    fun maak(stapel: List<KaartjeEntity>, voor: List<KaartjeEntity> = stapel, toeval: Random = Random): List<Quizvraag> =
        voor.shuffled(toeval).asSequence().mapNotNull { k ->
            val fout = stapel.filter { anders(k, it) }.distinctBy { Kaartjes.kaal(it.antwoord) }
                .sortedBy { afstand(k.antwoord, it.antwoord) }
                .take(2 * FOUTE).shuffled(toeval) // niet altijd dezelfde keuzes bij een volgende ronde
                .fold(emptyList<KaartjeEntity>()) { al, n -> if (al.size < FOUTE && al.all { anders(it, n) }) al + n else al }
            if (fout.size < MIN_FOUTE) null else Quizvraag(k, (fout + k).map { it.antwoord }.shuffled(toeval))
        }.take(PER_RONDE).toList()

    private fun anders(a: KaartjeEntity, b: KaartjeEntity): Boolean {
        if (a.id == b.id || a.bronzin.isNotEmpty() && a.bronzin == b.bronzin) return false
        val x = woorden(a.antwoord)
        val y = woorden(b.antwoord)
        return x.isNotEmpty() && y.isNotEmpty() && x.intersect(y).size <= MAX_GELIJK * minOf(x.size, y.size)
    }

    /** Het begin van de woorden die ertoe doen ("uitoefent" = "uitoefenen"); getallen altijd. */
    private fun woorden(t: String) = t.lowercase().split(Regex("[^\\p{L}\\d]+")).filter { it.length > 3 || it.any(Char::isDigit) }.map { it.take(6) }.toSet()
        .ifEmpty { setOf(Kaartjes.kaal(t)) - "" }

    private val JA_NEE = Regex("""^(?:ja|nee)\b.*""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))

    /** Antwoorden van hetzelfde soort (ja/nee, wel of geen getal) en ongeveer even lang verraden zichzelf niet. */
    private fun afstand(a: String, b: String): Double =
        abs(ln(a.length.toDouble() / b.length)) + (if (a.any(Char::isDigit) == b.any(Char::isDigit)) 0 else 1) + (if (JA_NEE.matches(a) == JA_NEE.matches(b)) 0 else 3)
}
