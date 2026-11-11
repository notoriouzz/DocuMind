package nl.documind.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import nl.documind.app.study.Palet

/** De vier hoofdkleuren van een palet (Material 3-rollen voor "primary"). */
private data class Hoofdkleuren(val primary: Long, val onPrimary: Long, val container: Long, val onContainer: Long)

/** Licht en donker per palet; STANDAARD gebruikt het gewone DocuMind-palet. */
private val paletten: Map<Palet, Pair<Hoofdkleuren, Hoofdkleuren>> = mapOf(
    Palet.OCEAAN to (Hoofdkleuren(0xFF006A6A, 0xFFFFFFFF, 0xFF9CF1F0, 0xFF002020) to Hoofdkleuren(0xFF80D5D4, 0xFF003737, 0xFF004F4F, 0xFF9CF1F0)),
    Palet.BOS to (Hoofdkleuren(0xFF3B6939, 0xFFFFFFFF, 0xFFBCF0B4, 0xFF002204) to Hoofdkleuren(0xFFA1D39A, 0xFF0A390F, 0xFF235024, 0xFFBCF0B4)),
    Palet.ZONSONDERGANG to (Hoofdkleuren(0xFF8F4C38, 0xFFFFFFFF, 0xFFFFDBD1, 0xFF3A0B01) to Hoofdkleuren(0xFFFFB5A0, 0xFF561F0F, 0xFF723523, 0xFFFFDBD1)),
    Palet.LAVENDEL to (Hoofdkleuren(0xFF6750A4, 0xFFFFFFFF, 0xFFEADDFF, 0xFF21005D) to Hoofdkleuren(0xFFD0BCFF, 0xFF381E72, 0xFF4F378B, 0xFFEADDFF)),
    Palet.ROBIJN to (Hoofdkleuren(0xFF904A49, 0xFFFFFFFF, 0xFFFFDAD8, 0xFF3B080A) to Hoofdkleuren(0xFFFFB3B0, 0xFF571D1E, 0xFF733333, 0xFFFFDAD8)),
    Palet.GOUD to (Hoofdkleuren(0xFF6D5E0F, 0xFFFFFFFF, 0xFFF8E287, 0xFF221B00) to Hoofdkleuren(0xFFDBC66E, 0xFF3A3000, 0xFF534600, 0xFFF8E287)),
)

/** Hoofdkleur van een palet, voor het voorbeeldrondje in Instellingen. */
fun paletVoorbeeld(palet: Palet, donker: Boolean): Color =
    paletten[palet]?.let { Color(if (donker) it.second.primary else it.first.primary) } ?: if (donker) DarkPrimary else LightPrimary

/** Past de hoofdkleuren van [palet] toe op een kleurenschema; de rest (achtergrond, tekst) blijft rustig gelijk. */
fun ColorScheme.metPalet(palet: Palet, donker: Boolean): ColorScheme {
    val (licht, donk) = paletten[palet] ?: return this
    val k = if (donker) donk else licht
    return copy(
        primary = Color(k.primary),
        onPrimary = Color(k.onPrimary),
        primaryContainer = Color(k.container),
        onPrimaryContainer = Color(k.onContainer),
        inversePrimary = Color(if (donker) licht.primary else donk.primary),
        surfaceTint = Color(k.primary),
    )
}
