package nl.documind.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import nl.documind.app.navigation.DocuMindNavHost
import nl.documind.app.ui.theme.DocuMindTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Edge-to-edge: de app tekent ook achter de status- en navigatiebalk.
        // Elk scherm gebruikt Scaffold, dat via innerPadding ruimte vrijhoudt voor die balken.
        enableEdgeToEdge()
        setContent {
            DocuMindTheme {
                DocuMindNavHost()
            }
        }
    }
}
