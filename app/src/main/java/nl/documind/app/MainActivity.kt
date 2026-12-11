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
            DocuMindTheme(darkTheme = donker, dynamicColor = instellingen.dynamischeKleuren) {
                DocuMindNavHost()
            }
        }
    }
}

