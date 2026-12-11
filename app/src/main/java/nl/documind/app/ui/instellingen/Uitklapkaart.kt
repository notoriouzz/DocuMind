package nl.documind.app.ui.instellingen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import nl.documind.app.R

/** Kaart met een titel; tik = de inhoud klapt open of dicht. De inhoud wordt pas gemaakt als de kaart open is. */
@Composable
fun Uitklapkaart(titel: String, modifier: Modifier = Modifier, inhoud: @Composable () -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val stand = stringResource(if (open) R.string.uitgeklapt else R.string.ingeklapt)
    ElevatedCard(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth()
                .clickable(role = Role.Button) { open = !open }
                .semantics { stateDescription = stand }
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(titel, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Icon(
                painterResource(R.drawable.ic_omlaag), contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.rotate(if (open) 180f else 0f),
            )
        }
        AnimatedVisibility(open) {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { inhoud() }
        }
    }
}

/** Scherm met terugpijl, een korte uitleg en daaronder uitklapkaarten (Handleiding, Open-source onderdelen). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UitklapScherm(titel: String, uitleg: String, onTerug: () -> Unit, kaarten: LazyListScope.() -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(titel) },
                navigationIcon = { IconButton(onClick = onTerug) { Icon(painterResource(R.drawable.ic_terug), stringResource(R.string.terug)) } },
            )
        },
    ) { binnen ->
        LazyColumn(
            Modifier.padding(binnen).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Text(uitleg, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp))
            }
            kaarten()
        }
    }
}
