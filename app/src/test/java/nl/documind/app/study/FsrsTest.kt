package nl.documind.app.study

import nl.documind.app.study.Beoordeling.GOED
import nl.documind.app.study.Beoordeling.MAKKELIJK
import nl.documind.app.study.Beoordeling.MOEILIJK
import nl.documind.app.study.Beoordeling.OPNIEUW
import org.junit.Assert.assertEquals
import org.junit.Test

/** Verwachte waarden uit de tests van py-fsrs (MIT), de officiële versie van FSRS-6. */
class FsrsTest {
    private val begin = 1_669_725_000_000L // 29-11-2022 12:30 UTC

    @Test
    fun zelfdeDagenAlsDeOfficieleVersie() {
        var g = Geheugen()
        var nu = begin
        val dagen = listOf(GOED, GOED, GOED, GOED, GOED, GOED, OPNIEUW, OPNIEUW, GOED, GOED, GOED, GOED, GOED).map { b ->
            g = Fsrs.beoordeel(g, b, nu)
            nu = g.volgende
            (g.volgende - g.laatst) / Fsrs.DAG
        }
        assertEquals(listOf<Long>(0, 2, 11, 46, 163, 498, 0, 0, 2, 4, 7, 12, 21), dagen)
    }

    @Test
    fun zelfdeGeheugenstandAlsDeOfficieleVersie() {
        var g = Geheugen()
        var nu = begin
        listOf(OPNIEUW to 0, GOED to 0, GOED to 1, GOED to 3, GOED to 8, GOED to 21).forEach { (b, dagen) ->
            nu += dagen * Fsrs.DAG
            g = Fsrs.beoordeel(g, b, nu)
        }
        assertEquals(53.62691, g.stabiliteit, 1e-4)
        assertEquals(6.3574867, g.moeilijkheid, 1e-4)
    }

    @Test
    fun steedsMakkelijkWordtNooitMakkelijkerDanEen() {
        var g = Geheugen()
        repeat(10) { g = Fsrs.beoordeel(g, MAKKELIJK, begin + it) }
        assertEquals(1.0, g.moeilijkheid, 0.0)
    }

    @Test
    fun leerstappen() {
        fun minuten(g: Geheugen) = (g.volgende - g.laatst) / 1000 / 60.0
        val nieuw = Geheugen()
        assertEquals(1.0, minuten(Fsrs.beoordeel(nieuw, OPNIEUW, begin)), 0.0)
        assertEquals(5.5, minuten(Fsrs.beoordeel(nieuw, MOEILIJK, begin)), 0.0)
        val goed = Fsrs.beoordeel(nieuw, GOED, begin)
        assertEquals(10.0, minuten(goed), 0.0)
        assertEquals(10.0, minuten(Fsrs.beoordeel(goed, MOEILIJK, begin)), 0.0)
        val bekend = Fsrs.beoordeel(nieuw, MAKKELIJK, begin)
        assertEquals(Leerfase.HERHALEN, bekend.fase)
        val vergeten = Fsrs.beoordeel(bekend, OPNIEUW, begin + 8 * Fsrs.DAG)
        assertEquals(Leerfase.HERLEREN, vergeten.fase)
        assertEquals(15.0, minuten(Fsrs.beoordeel(vergeten, MOEILIJK, vergeten.volgende)), 0.0)
    }
}
