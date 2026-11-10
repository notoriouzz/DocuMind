package nl.documind.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import nl.documind.app.ui.theme.DocuMindTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Edge-to-edge: de app tekent ook achter de status- en navigatiebalk.
        // Scaffold geeft via innerPadding door hoeveel ruimte die balken innemen.
        enableEdgeToEdge()
        setContent {
            DocuMindTheme {
                ThemaVoorbeeldScherm()
            }
        }
    }
}

// TIJDELIJK (stap 2.3): toont het thema. Wordt in stap 2.4 vervangen door het startscherm.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemaVoorbeeldScherm() {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = { CenterAlignedTopAppBar(title = { Text("DocuMind") }) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Themavoorbeeld", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Dit scherm laat de kleuren en tekststijlen van DocuMind zien. " +
                    "Lange teksten krijgen wat extra regelafstand, zodat ze rustig lezen.",
                style = MaterialTheme.typography.bodyLarge
            )

            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Kaart", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Zo zien documenten en flashcards er straks ongeveer uit.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {}) { Text("Hoofdknop") }
                FilledTonalButton(onClick = {}) { Text("Tweede") }
                OutlinedButton(onClick = {}) { Text("Rand") }
            }

            Kleurvlak("Primary container", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
            Kleurvlak("Secondary container", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
            Kleurvlak("Tertiary container (accent)", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
            Kleurvlak("Error container", MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
        }
    }
}

@Composable
private fun Kleurvlak(naam: String, achtergrond: androidx.compose.ui.graphics.Color, tekst: androidx.compose.ui.graphics.Color) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = achtergrond, contentColor = tekst)
    ) {
        Text(naam, modifier = Modifier.padding(16.dp), style = MaterialTheme.typography.titleSmall)
    }
}

@Preview(showBackground = true)
@Composable
fun ThemaVoorbeeldPreview() {
    DocuMindTheme { ThemaVoorbeeldScherm() }
}
