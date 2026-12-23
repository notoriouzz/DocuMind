package nl.documind.app.ui.instellingen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import nl.documind.app.R
import nl.documind.app.navigation.Uitspraaklijst
import nl.documind.app.ui.Lijn
import nl.documind.app.ui.viewer.LosVoorlezenKnop
import nl.documind.app.ui.viewer.LosseTekst

/** Eigen uitspraak voor het voorlezen: woorden die de stem verkeerd zegt, met hoe ze moeten klinken. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UitspraakScherm(onTerug: () -> Unit, viewModel: InstellingenViewModel = viewModel(factory = InstellingenViewModel.Factory)) {
    val lijst by viewModel.uitspraak.collectAsStateWithLifecycle()
    var woord by rememberSaveable { mutableStateOf("") }
    var klinkt by rememberSaveable { mutableStateOf("") }
    val eenWoord = woord.trim().none { it.isWhitespace() }

    @Composable
    fun Luister(naam: String, gezegd: String) =
        LosVoorlezenKnop(LosseTekst(Uitspraaklijst, R.string.uitspraak, "$naam $gezegd".hashCode().toLong()), naam, enabled = gezegd.isNotBlank()) { gezegd }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.uitspraak)) },
                navigationIcon = { IconButton(onClick = onTerug) { Icon(painterResource(R.drawable.ic_terug), stringResource(R.string.terug)) } },
            )
        },
    ) { binnen ->
        LazyColumn(Modifier.padding(binnen).imePadding().fillMaxSize()) {
            item {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.uitspraak_uitleg), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(
                        woord, { woord = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.uitspraak_woord)) }, singleLine = true,
                        isError = !eenWoord, supportingText = if (eenWoord) null else { { Text(stringResource(R.string.uitspraak_een_woord)) } },
                    )
                    OutlinedTextField(
                        klinkt, { klinkt = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.uitspraak_klinkt)) }, singleLine = true,
                        trailingIcon = { Luister(woord, klinkt) },
                    )
                    Button(
                        onClick = { viewModel.zetUitspraak(woord, klinkt); woord = ""; klinkt = "" },
                        enabled = woord.isNotBlank() && eenWoord && klinkt.isNotBlank(), modifier = Modifier.align(Alignment.End),
                    ) { Text(stringResource(R.string.toevoegen)) }
                }
            }
            items(lijst.toList().sortedBy { it.first }, key = { it.first }) { (naam, gezegd) ->
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                        Text(naam, style = MaterialTheme.typography.titleMedium)
                        Text(gezegd, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Luister(naam, gezegd)
                    IconButton(onClick = { viewModel.zetUitspraak(naam, null) }) {
                        Icon(painterResource(R.drawable.ic_prullenbak), stringResource(R.string.verwijderen_van, naam), tint = MaterialTheme.colorScheme.error)
                    }
                }
                Lijn()
            }
        }
    }
}
