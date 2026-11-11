package nl.documind.app.study

import kotlin.random.Random

/** Soorten acties die XP opleveren, met het aantal punten. */
enum class XpSoort(val punten: Int) {
    PAGINA_GELEZEN(1),
    PAGINA_BELUISTERD(1),
    BLADWIJZER(2),
    MARKEERWOORD(3),
    NOTITIE(10),
    DOCUMENT(20),
    FLASHCARD(25),      // fase 6
    SAMENVATTING(50),   // fase 6
    /** Bonus voor een gehaalde dagelijkse uitdaging; punten staan in de uitdaging zelf. */
    UITDAGING(0),
}

/** Dagelijkse uitdaging uit `assets/uitdagingen.json`. */
data class Uitdaging(
    val id: String,
    val titel: String,
    /** Naam van een [XpSoort] die meetelt. */
    val soort: String,
    val doel: Int,
    val xp: Int,
    /** "lezen" (elke dag precies één) of "overig". */
    val groep: String = "overig",
)

/** Kleurenpalet dat vanaf een bepaald level vrijkomt. */
enum class Palet(val vanafLevel: Int) {
    STANDAARD(1), OCEAAN(2), BOS(3), ZONSONDERGANG(4), LAVENDEL(5), ROBIJN(7), GOUD(10)
}

/** Badges: behaald als [waarde] (uit de totalen) het [doel] haalt. */
enum class Badge(val doel: Int) {
    EERSTE_PAGINA(1), BOEKENWURM(100), WETSKENNER(1000),
    EERSTE_NOTITIE(1), AANTEKENAAR(25),
    LUISTERAAR(20),
    REEKS_3(3), REEKS_7(7), REEKS_30(30),
    DOORZETTER(10),
}

/** Aantal acties van één soort op één dag, met de punten (uit de database). */
data class DagTelling(val soort: String, val dag: Int, val aantal: Int, val punten: Int)

data class UitdagingStand(val uitdaging: Uitdaging, val gedaan: Int) {
    val klaar: Boolean get() = gedaan >= uitdaging.doel
}

/** Alles wat de schermen over het spel moeten weten. */
data class Spelstand(
    val totaalXp: Int = 0,
    val level: Int = 1,
    /** XP binnen het huidige level en hoeveel er nodig is voor het volgende. */
    val xpInLevel: Int = 0,
    val xpLevelGrootte: Int = Spel.drempel(2),
    /** Aantal dagen op rij met minstens één actie (tot en met vandaag of gisteren). */
    val reeks: Int = 0,
    val uitdagingen: List<UitdagingStand> = emptyList(),
    val badges: Map<Badge, Boolean> = emptyMap(),
) {
    val badgePlekken: Int get() = Spel.badgePlekken(level)
    val behaald: List<Badge> get() = badges.filterValues { it }.keys.toList()
}

object Spel {

    /** Totale XP die nodig is om [level] te bereiken: 0, 100, 300, 600, 1000, 1500 … */
    fun drempel(level: Int): Int = 50 * (level - 1) * level

    fun level(xp: Int): Int {
        var l = 1
        while (xp >= drempel(l + 1)) l++
        return l
    }

    /** Badge-plekken in de kop: 1 op level 1, één extra per 2 levels, hoogstens 5. */
    fun badgePlekken(level: Int): Int = (1 + (level - 1) / 2).coerceAtMost(5)

    /** Paletten die nieuw vrijkomen op precies [level]. */
    fun nieuwOpLevel(level: Int): List<Palet> = Palet.entries.filter { it.vanafLevel == level }

    /**
     * Aantal dagen op rij met een actie, eindigend vandaag; is er vandaag nog niets gedaan,
     * dan telt de reeks tot en met gisteren (de reeks is dan nog niet verbroken).
     */
    fun reeks(dagen: Set<Int>, vandaag: Int): Int {
        var dag = if (vandaag in dagen) vandaag else vandaag - 1
        var n = 0
        while (dag in dagen) { n++; dag-- }
        return n
    }

    /** Langste reeks ooit (voor de reeks-badges, die je houdt als de reeks later breekt). */
    fun langsteReeks(dagen: Set<Int>): Int {
        var beste = 0
        for (d in dagen) if (d - 1 !in dagen) {
            var n = 0
            while (d + n in dagen) n++
            beste = maxOf(beste, n)
        }
        return beste
    }

    /** De uitdagingen van [dag]: één uit de groep "lezen" en twee andere, elke dag anders maar vast voor die dag. */
    fun uitdagingenVan(alle: List<Uitdaging>, dag: Int): List<Uitdaging> {
        val r = Random(dag * 7919L + 17)
        val lezen = alle.filter { it.groep == "lezen" }
        val overig = alle.filter { it.groep != "lezen" }.shuffled(r)
        return listOfNotNull(lezen.takeIf { it.isNotEmpty() }?.random(r)) + overig.take(2)
    }

    /** Berekent de hele stand uit de tellingen per soort en dag. */
    fun stand(tellingen: List<DagTelling>, alleUitdagingen: List<Uitdaging>, vandaag: Int): Spelstand {
        val totaal = tellingen.sumOf { it.punten }
        val level = level(totaal)
        val actieDagen = tellingen.filter { it.soort != XpSoort.UITDAGING.name && it.aantal > 0 }.map { it.dag }.toSet()
        val perSoort = tellingen.groupBy { it.soort }.mapValues { (_, l) -> l.sumOf { it.aantal } }
        fun totaalVan(s: XpSoort) = perSoort[s.name] ?: 0
        val vandaagPerSoort = tellingen.filter { it.dag == vandaag }.associate { it.soort to it.aantal }
        val langste = langsteReeks(actieDagen)
        val badges = Badge.entries.associateWith { b ->
            val waarde = when (b) {
                Badge.EERSTE_PAGINA, Badge.BOEKENWURM, Badge.WETSKENNER -> totaalVan(XpSoort.PAGINA_GELEZEN) + totaalVan(XpSoort.PAGINA_BELUISTERD)
                Badge.EERSTE_NOTITIE, Badge.AANTEKENAAR -> totaalVan(XpSoort.NOTITIE)
                Badge.LUISTERAAR -> totaalVan(XpSoort.PAGINA_BELUISTERD)
                Badge.REEKS_3, Badge.REEKS_7, Badge.REEKS_30 -> langste
                Badge.DOORZETTER -> totaalVan(XpSoort.UITDAGING)
            }
            waarde >= b.doel
        }
        return Spelstand(
            totaalXp = totaal,
            level = level,
            xpInLevel = totaal - drempel(level),
            xpLevelGrootte = drempel(level + 1) - drempel(level),
            reeks = reeks(actieDagen, vandaag),
            uitdagingen = uitdagingenVan(alleUitdagingen, vandaag).map { UitdagingStand(it, vandaagPerSoort[it.soort] ?: 0) },
            badges = badges,
        )
    }
}
