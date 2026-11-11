package nl.documind.app.ui.viewer

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import nl.documind.app.data.LeesKleur
import nl.documind.app.rag.KopHerkenner

/** Kleuren van de leesmodus: papier (achtergrond) en inkt (tekst). */
data class Leeskleuren(val papier: Color, val inkt: Color)

object Leesmodus {

    fun kleuren(kleur: LeesKleur): Leeskleuren = when (kleur) {
        LeesKleur.NORMAAL -> Leeskleuren(Color.White, Color(0xFF1B1B1B))
        LeesKleur.BEIGE -> Leeskleuren(Color(0xFFF4ECD8), Color(0xFF4A3B2A))   // sepia: rustig voor de ogen
        LeesKleur.NACHT -> Leeskleuren(Color(0xFF1C1B1A), Color(0xFFD6D2CB))   // donker papier, lichte (niet witte) tekst
    }

    /**
     * Kleurfilter voor de PDF-afbeelding: wit → papierkleur, zwart → inktkleur (per kleurkanaal recht evenredig).
     * Bij NACHT wordt de pagina daardoor "omgekeerd". null = geen filter (normaal).
     */
    fun filter(kleur: LeesKleur): ColorFilter? {
        if (kleur == LeesKleur.NORMAAL) return null
        val (papier, inkt) = kleuren(kleur)
        fun schaal(p: Float, i: Float) = (p - i)         // per 0..1 kanaal
        fun basis(i: Float) = i * 255f                    // verschuiving in 0..255
        return ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    schaal(papier.red, inkt.red), 0f, 0f, 0f, basis(inkt.red),
                    0f, schaal(papier.green, inkt.green), 0f, 0f, basis(inkt.green),
                    0f, 0f, schaal(papier.blue, inkt.blue), 0f, basis(inkt.blue),
                    0f, 0f, 0f, 1f, 0f,
                )
            )
        )
    }

    /**
     * Maakt van PDF-tekst (met een regeleinde aan het eind van elke regel) lopende alinea's:
     * regels worden samengevoegd, behalve na een zinseinde of rond een kop. Afbrekingen ("ondersteu-\nnende") worden hersteld.
     */
    fun alineas(tekst: String): List<String> {
        val uit = mutableListOf<String>()
        val huidig = StringBuilder()
        fun klaar() { if (huidig.isNotBlank()) uit += huidig.toString().trim(); huidig.clear() }
        // Kop die over meer regels loopt ("Artikel 10.1 (overleg … voorberei-" + "dingsbesluit)")
        var kop: StringBuilder? = null
        var kopRegels = 0
        for (ruw in tekst.lines()) {
            val regel = ruw.trim()
            if (regel.isEmpty()) { klaar(); continue }
            val k = kop
            if (k != null) {
                if (k.endsWith("-")) { k.setLength(k.length - 1); k.append(regel) } else k.append(' ').append(regel)
                kopRegels++
                if (!KopHerkenner.looptDoor(k.toString()) || kopRegels >= 3) { uit += k.toString(); kop = null }
                continue
            }
            if (KopHerkenner.herken(regel) != null) {
                klaar()
                if (KopHerkenner.looptDoor(regel)) { kop = StringBuilder(regel); kopRegels = 0 } else uit += regel
                continue
            }
            when {
                huidig.isEmpty() -> huidig.append(regel)
                huidig.endsWith("-") && regel.first().isLowerCase() -> { huidig.setLength(huidig.length - 1); huidig.append(regel) }
                else -> huidig.append(' ').append(regel)
            }
            // Zin of opsomming eindigt hier → nieuwe alinea
            if (regel.endsWith('.') || regel.endsWith(':') || regel.endsWith(';') || regel.endsWith('?') || regel.endsWith('!')) klaar()
        }
        kop?.let { uit += it.toString() }
        klaar()
        return uit
    }
}

/** Kleur van de zin die voorgelezen wordt (lichtblauw, doorzichtig). */
const val VOORLEES_KLEUR = 0x6640A0FFL

/**
 * Waar staat de voorgelezen [zin] in [alinea]? Zoekt het begin (eerste 3 woorden) en het eind (laatste 3 woorden),
 * waarbij witruimte niet uitmaakt. Begint de zin hier niet, dan null. Loopt de zin door naar de volgende alinea,
 * dan tot het eind van deze alinea.
 */
fun zinBereik(alinea: String, zin: String): IntRange? {
    val woorden = zin.split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (woorden.isEmpty()) return null
    fun patroon(w: List<String>) = Regex(w.joinToString("\\s+") { Regex.escape(it) })
    val begin = patroon(woorden.take(3)).find(alinea) ?: return null
    val eind = patroon(woorden.takeLast(3)).find(alinea, begin.range.first)
    return begin.range.first..(eind?.range?.last ?: alinea.lastIndex)
}

/** Een gekleurd vlak over de pagina (in PDF-punten), bijv. een zoektreffer of eigen markeerwoord. */
data class Markering(val vlak: android.graphics.RectF, val kleur: Long)
