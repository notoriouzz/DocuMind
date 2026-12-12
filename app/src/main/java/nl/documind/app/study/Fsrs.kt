package nl.documind.app.study

import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt

/** Hoe goed wist je het? De volgorde (1..4) hoort bij de formules. */
enum class Beoordeling { OPNIEUW, MOEILIJK, GOED, MAKKELIJK }

/** LEREN = nieuw, binnen een paar minuten terug; HERHALEN = na dagen; HERLEREN = was bekend, maar vergeten. */
enum class Leerfase { LEREN, HERHALEN, HERLEREN }

/**
 * Geheugenstand van één kaartje. [stabiliteit] = na hoeveel dagen je het nog met 90% kans weet,
 * [moeilijkheid] = 1 (makkelijk) tot 10; beide 0 bij een nieuw kaartje. Tijden in ms.
 */
data class Geheugen(
    val stabiliteit: Double = 0.0,
    val moeilijkheid: Double = 0.0,
    val fase: Leerfase = Leerfase.LEREN,
    val stap: Int = 0,
    val laatst: Long = 0,
    val volgende: Long = 0,
)

/**
 * Herhaalschema FSRS-6 met de standaardwaarden: bepaalt wanneer je een kaartje weer ziet.
 * Eigen versie van de gepubliceerde formules; FsrsTest vergelijkt met de uitkomsten van py-fsrs (MIT).
 * shortcut: geen willekeurige spreiding van de dagen; toevoegen als er te veel kaartjes op één dag vallen.
 */
object Fsrs {
    private val W = doubleArrayOf(
        0.212, 1.2931, 2.3065, 8.2956, 6.4133, 0.8334, 3.0194, 0.001, 1.8722, 0.1666, 0.796,
        1.4835, 0.0614, 0.2629, 1.6483, 0.6014, 1.8729, 0.5425, 0.0912, 0.0658, 0.1542,
    )
    private val VERVAL = -W[20]
    private val FACTOR = 0.9.pow(1 / VERVAL) - 1
    /** Gewenste kans dat je het nog weet op het moment van herhalen. */
    private const val ONTHOUDEN = 0.9
    private const val MAX_DAGEN = 36_500
    const val MINUUT = 60_000L
    const val DAG = 86_400_000L
    private val LEERSTAPPEN = longArrayOf(1 * MINUUT, 10 * MINUUT)
    private val HERLEERSTAPPEN = longArrayOf(10 * MINUUT)

    fun beoordeel(g: Geheugen, b: Beoordeling, nu: Long): Geheugen {
        val nieuw = g.stabiliteit == 0.0
        val dagen = ((nu - g.laatst) / DAG).coerceAtLeast(0)
        val stabiliteit = when {
            nieuw -> W[b.ordinal]
            dagen < 1 -> zelfdeDag(g.stabiliteit, b)
            else -> volgendeStabiliteit(g, b, kans(g.stabiliteit, dagen))
        }.coerceAtLeast(0.001)
        val moeilijkheid = if (nieuw) beginMoeilijkheid(b).coerceIn(1.0, 10.0) else volgendeMoeilijkheid(g.moeilijkheid, b)

        var fase = g.fase
        var stap = g.stap
        val wacht: Long
        if (fase == Leerfase.HERHALEN && b == Beoordeling.OPNIEUW) {
            fase = Leerfase.HERLEREN
            stap = 0
            wacht = HERLEERSTAPPEN[0]
        } else {
            val stappen = if (fase == Leerfase.HERLEREN) HERLEERSTAPPEN else LEERSTAPPEN
            val klaar = fase == Leerfase.HERHALEN || b == Beoordeling.MAKKELIJK || (b == Beoordeling.GOED && stap + 1 >= stappen.size)
            if (klaar) {
                fase = Leerfase.HERHALEN
                stap = 0
                wacht = dagenTotHerhalen(stabiliteit) * DAG
            } else {
                stap = when (b) { Beoordeling.OPNIEUW -> 0; Beoordeling.GOED -> stap + 1; else -> stap }
                wacht = when {
                    b != Beoordeling.MOEILIJK || stap > 0 -> stappen[stap]
                    stappen.size == 1 -> stappen[0] * 3 / 2
                    else -> (stappen[0] + stappen[1]) / 2
                }
            }
        }
        return Geheugen(stabiliteit, moeilijkheid, fase, stap, nu, nu + wacht)
    }

    /** Kans (0..1) dat je het na [dagen] nog weet. */
    private fun kans(stabiliteit: Double, dagen: Long) = (1 + FACTOR * dagen / stabiliteit).pow(VERVAL)

    private fun dagenTotHerhalen(stabiliteit: Double): Int =
        (stabiliteit / FACTOR * (ONTHOUDEN.pow(1 / VERVAL) - 1)).roundToInt().coerceIn(1, MAX_DAGEN)

    private fun beginMoeilijkheid(b: Beoordeling) = W[4] - exp(W[5] * b.ordinal) + 1

    private fun volgendeMoeilijkheid(m: Double, b: Beoordeling): Double {
        val gedempt = m + (10 - m) * -(W[6] * (b.ordinal - 2)) / 9
        return (W[7] * beginMoeilijkheid(Beoordeling.MAKKELIJK) + (1 - W[7]) * gedempt).coerceIn(1.0, 10.0)
    }

    private fun zelfdeDag(s: Double, b: Beoordeling): Double {
        val groei = exp(W[17] * (b.ordinal - 2 + W[18])) * s.pow(-W[19])
        return s * if (b == Beoordeling.OPNIEUW) groei else groei.coerceAtLeast(1.0)
    }

    private fun volgendeStabiliteit(g: Geheugen, b: Beoordeling, kans: Double): Double {
        val s = g.stabiliteit
        val m = g.moeilijkheid
        if (b == Beoordeling.OPNIEUW) return minOf(
            W[11] * m.pow(-W[12]) * ((s + 1).pow(W[13]) - 1) * exp((1 - kans) * W[14]),
            s / exp(W[17] * W[18]),
        )
        val bonus = when (b) { Beoordeling.MOEILIJK -> W[15]; Beoordeling.MAKKELIJK -> W[16]; else -> 1.0 }
        return s * (1 + exp(W[8]) * (11 - m) * s.pow(-W[9]) * (exp((1 - kans) * W[10]) - 1) * bonus)
    }
}
