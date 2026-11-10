package nl.documind.app.ui.start

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import nl.documind.app.R
import nl.documind.app.navigation.AiChat
import nl.documind.app.navigation.Bibliotheek
import nl.documind.app.navigation.Documenten
import nl.documind.app.navigation.Flashcards
import nl.documind.app.navigation.Instellingen
import nl.documind.app.navigation.Mindmaps
import nl.documind.app.navigation.Quiz
import nl.documind.app.navigation.Samenvattingen
import nl.documind.app.ui.theme.DocuMindTheme

/** Eén tegel op het startscherm. */
private data class Onderdeel(
    @param:StringRes val titel: Int,
    @param:StringRes val omschrijving: Int,
    val route: Any
)

private val onderdelen = listOf(
    Onderdeel(R.string.documenten, R.string.documenten_omschrijving, Documenten),
    Onderdeel(R.string.ai_chat, R.string.ai_chat_omschrijving, AiChat),
    Onderdeel(R.string.mindmaps, R.string.mindmaps_omschrijving, Mindmaps),
    Onderdeel(R.string.flashcards, R.string.flashcards_omschrijving, Flashcards),
    Onderdeel(R.string.quiz, R.string.quiz_omschrijving, Quiz),
    Onderdeel(R.string.samenvattingen, R.string.samenvattingen_omschrijving, Samenvattingen),
    Onderdeel(R.string.bibliotheek, R.string.bibliotheek_omschrijving, Bibliotheek),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StartScherm(onOpen: (route: Any) -> Unit) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = { onOpen(Instellingen) }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_instellingen),
                            contentDescription = stringResource(R.string.instellingen)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Kop over de volle breedte
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(Modifier.padding(bottom = 4.dp)) {
                    Text(stringResource(R.string.start_welkom), style = MaterialTheme.typography.headlineMedium)
                    Text(
                        stringResource(R.string.start_uitleg),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            items(onderdelen) { onderdeel ->
                OnderdeelTegel(onderdeel, onClick = { onOpen(onderdeel.route) })
            }
        }
    }
}

@Composable
private fun OnderdeelTegel(onderdeel: Onderdeel, onClick: () -> Unit) {
    ElevatedCard(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 120.dp)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                stringResource(onderdeel.titel),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                stringResource(onderdeel.omschrijving),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun StartSchermPreview() {
    DocuMindTheme { StartScherm(onOpen = {}) }
}
