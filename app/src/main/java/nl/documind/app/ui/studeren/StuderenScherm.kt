package nl.documind.app.ui.studeren

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import nl.documind.app.R
import nl.documind.app.ui.InstellingenKnop
import nl.documind.app.ui.RuimteVoorPil

private data class Studiehulp(@param:StringRes val titel: Int, @param:StringRes val uitleg: Int, @param:DrawableRes val icoon: Int)

private val hulpen = listOf(
    Studiehulp(R.string.samenvattingen, R.string.studeren_samenvatten_uitleg, R.drawable.ic_onderdeel_samenvatting),
    Studiehulp(R.string.flashcards, R.string.studeren_flashcards_uitleg, R.drawable.ic_onderdeel_flashcards),
    Studiehulp(R.string.quiz, R.string.studeren_quiz_uitleg, R.drawable.ic_onderdeel_quiz),
    Studiehulp(R.string.mindmaps, R.string.studeren_mindmap_uitleg, R.drawable.ic_onderdeel_mindmap),
)

/**
 * Eén plek voor de studiehulpen. Wat nog gebouwd wordt (fase 6) staat er met "Binnenkort",
 * zonder knoppen die nergens heen gaan.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StuderenScherm(onSamenvattingen: () -> Unit, onFlashcards: () -> Unit, onQuiz: () -> Unit, onInstellingen: () -> Unit) {
    val klaar = mapOf(R.string.samenvattingen to onSamenvattingen, R.string.flashcards to onFlashcards, R.string.quiz to onQuiz)
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(title = { Text(stringResource(R.string.studeren)) }, actions = { InstellingenKnop(onInstellingen) })
        }
    ) { binnen ->
        LazyColumn(
            Modifier.padding(binnen).fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = RuimteVoorPil + 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text(
                    stringResource(R.string.studeren_uitleg),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }
            items(hulpen) { h ->
                val onOpen = klaar[h.titel]
                ElevatedCard(Modifier.fillMaxWidth().then(if (onOpen != null) Modifier.clip(CardDefaults.elevatedShape).clickable(role = Role.Button, onClick = onOpen) else Modifier)) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(painterResource(h.icoon), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
                        }
                        Column(Modifier.weight(1f).padding(start = 14.dp)) {
                            Text(stringResource(h.titel), style = MaterialTheme.typography.titleMedium)
                            Text(stringResource(h.uitleg), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (onOpen != null) Icon(painterResource(R.drawable.ic_verder), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        else Text(
                            stringResource(R.string.binnenkort),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest).padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }
    }
}
