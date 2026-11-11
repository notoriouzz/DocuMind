package nl.documind.app.study

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import nl.documind.app.data.InstellingenRepository
import nl.documind.app.data.db.XpDao
import nl.documind.app.data.db.XpEntity
import java.time.LocalDate

/**
 * XP verdienen en de spelstand volgen (level, reeks, uitdagingen, badges). Alles blijft op de telefoon.
 * Staat de gamificatie uit in Instellingen, dan wordt er niets bijgehouden.
 */
class GamificatieRepository(
    private val dao: XpDao,
    private val instellingen: InstellingenRepository,
    private val uitdagingen: List<Uitdaging>,
    private val vandaag: () -> Int = { LocalDate.now().toEpochDay().toInt() },
) {
    /** Eigen scope: XP wordt ook opgeslagen als het scherm net gesloten wordt. */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Dagnummer, elke minuut gecontroleerd: om middernacht beginnen de uitdagingen opnieuw. */
    private val dag: Flow<Int> = flow { while (true) { emit(vandaag()); delay(60_000) } }.distinctUntilChanged()

    val stand: Flow<Spelstand> = combine(dao.volgTellingen(), dag) { tellingen, d ->
        Spel.stand(tellingen.map { DagTelling(it.soort, it.dag, it.aantal, it.punten) }, uitdagingen, d)
    }

    val aan: Flow<Boolean> = instellingen.instellingen.map { it.gamificatie }.distinctUntilChanged()

    /**
     * XP voor een actie; [sleutel] maakt de actie uniek (dezelfde sleutel telt maar één keer).
     * [perDag]: de actie mag elke dag opnieuw tellen (bijv. dezelfde pagina morgen weer lezen).
     */
    fun verdien(soort: XpSoort, sleutel: String, perDag: Boolean = false) {
        scope.launch { verdienNu(soort, sleutel, perDag) }
    }

    /** Zoals [verdien], maar wacht tot het opgeslagen is. Geeft true als er XP bij kwam. */
    suspend fun verdienNu(soort: XpSoort, sleutel: String, perDag: Boolean = false): Boolean {
        if (!instellingen.instellingen.first().gamificatie) return false
        val d = vandaag()
        val nu = System.currentTimeMillis()
        val id = dao.voegToe(XpEntity(sleutel = "${soort.name.lowercase()}:$sleutel" + (if (perDag) ":$d" else ""), soort = soort.name, punten = soort.punten, dag = d, tijd = nu))
        if (id == -1L) return false
        // Uitdaging van vandaag gehaald? Dan één keer de bonus
        val vandaagGedaan = dao.tellingenVan(d).associate { it.soort to it.aantal }
        Spel.uitdagingenVan(uitdagingen, d)
            .filter { it.soort == soort.name && (vandaagGedaan[it.soort] ?: 0) >= it.doel }
            .forEach { u ->
                dao.voegToe(XpEntity(sleutel = "uitdaging:${u.id}:$d", soort = XpSoort.UITDAGING.name, punten = u.xp, dag = d, tijd = nu))
            }
        return true
    }

    /** De "Level omhoog"-melding voor [level] is getoond. */
    suspend fun levelGezien(level: Int) = instellingen.zetGezienLevel(level)

    companion object {
        /** Leest de dagelijkse uitdagingen uit `assets/uitdagingen.json`. */
        fun laadUitdagingen(context: Context): List<Uitdaging> =
            runCatching {
                val lijst = org.json.JSONArray(context.assets.open("uitdagingen.json").bufferedReader().use { it.readText() })
                List(lijst.length()) { i ->
                    val o = lijst.getJSONObject(i)
                    Uitdaging(o.getString("id"), o.getString("titel"), o.getString("soort"), o.getInt("doel"), o.getInt("xp"), o.optString("groep", "overig"))
                }
            }.getOrDefault(emptyList())
    }
}
