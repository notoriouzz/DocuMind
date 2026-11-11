package nl.documind.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.documind.app.data.Instellingen
import nl.documind.app.data.ThemaKeuze
import nl.documind.app.navigation.DocuMindNavHost
import nl.documind.app.ui.theme.DocuMindTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import nl.documind.app.study.Palet
import nl.documind.app.ui.spel.LevelOmhoogMelding

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Edge-to-edge: de app tekent ook achter de status- en navigatiebalk.
        // Elk scherm gebruikt Scaffold, dat via innerPadding ruimte vrijhoudt voor die balken.
        enableEdgeToEdge()
        val instellingenFlow = (application as DocuMindApp).container.instellingenRepository.instellingen
        setContent {
            val instellingen by instellingenFlow.collectAsStateWithLifecycle(initialValue = Instellingen())
            val donker = when (instellingen.thema) {
                ThemaKeuze.SYSTEEM -> isSystemInDarkTheme()
                ThemaKeuze.LICHT -> false
                ThemaKeuze.DONKER -> true
            }
            // Iconen in status- en navigatiebalk licht of donker, passend bij het gekozen thema
            LaunchedEffect(donker) {
                val stijl = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { donker }
                enableEdgeToEdge(statusBarStyle = stijl, navigationBarStyle = stijl)
            }
            // Kleurenpalet is een beloning van de gamificatie; staat die uit, dan het standaardpalet
            val palet = if (instellingen.gamificatie) instellingen.palet else Palet.STANDAARD
            DocuMindTheme(darkTheme = donker, dynamicColor = instellingen.dynamischeKleuren, palet = palet) {
                Box {
                    DocuMindNavHost()
                    LevelOmhoog()
                }
            }
        }
    }
}

/**
 * Toont "Level omhoog!" bovenaan zodra het level hoger is dan het laatst getoonde level.
 * Verdwijnt na 6 seconden of bij een tik; daarna wordt het level als gezien bewaard.
 */
@Composable
private fun LevelOmhoog() {
    val container = (LocalContext.current.applicationContext as DocuMindApp).container
    val stand by container.gamificatie.stand.collectAsStateWithLifecycle(initialValue = null)
    val instellingen by container.instellingenRepository.instellingen.collectAsStateWithLifecycle(initialValue = null)
    val s = stand
    val i = instellingen
    // Pas vergelijken als beide geladen zijn, anders lijkt het even alsof je een level omhoog ging
    val nieuw = if (s != null && i != null && i.gamificatie && s.level > i.gezienLevel) s.level else null
    val scope = rememberCoroutineScope()
    val sluit: () -> Unit = { nieuw?.let { scope.launch { container.gamificatie.levelGezien(it) } } }
    LaunchedEffect(nieuw) {
        if (nieuw != null) { delay(6_000); container.gamificatie.levelGezien(nieuw) }
    }
    // Level lager dan het laatst getoonde (bijv. XP gewist)? Dan terugzetten, zodat de melding later weer komt
    LaunchedEffect(s?.level, i?.gezienLevel) {
        if (s != null && i != null && s.level < i.gezienLevel) container.gamificatie.levelGezien(s.level)
    }
    LevelOmhoogMelding(nieuw, onSluit = sluit)
}
