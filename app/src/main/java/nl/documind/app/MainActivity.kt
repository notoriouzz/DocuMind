package nl.documind.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.documind.app.data.Instellingen
import nl.documind.app.data.ThemaKeuze
import nl.documind.app.navigation.DocuMindNavHost
import nl.documind.app.ui.theme.DocuMindTheme

class MainActivity : ComponentActivity() {
    /** Document om te openen na een tik op de voorleesmelding; 0 = geen. */
    private var openDocument by mutableLongStateOf(0)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openDocument = intent.getLongExtra(OPEN_DOCUMENT, 0)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Niet nog eens na het draaien van het scherm
        if (savedInstanceState == null) openDocument = intent.getLongExtra(OPEN_DOCUMENT, 0)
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
                DocuMindNavHost(openDocument, onGeopend = { openDocument = 0 })
            }
        }
    }

    companion object {
        const val OPEN_DOCUMENT = "openDocument"
    }
}
