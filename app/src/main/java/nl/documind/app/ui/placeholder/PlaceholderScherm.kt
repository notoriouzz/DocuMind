package nl.documind.app.ui.placeholder

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import nl.documind.app.R
import nl.documind.app.ui.theme.DocuMindTheme

/** Leeg scherm voor een onderdeel dat nog gebouwd moet worden. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaceholderScherm(@StringRes titel: Int, fase: Int, onTerug: () -> Unit) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(titel)) },
                navigationIcon = {
                    IconButton(onClick = onTerug) {
                        Icon(
                            painter = painterResource(R.drawable.ic_terug),
                            contentDescription = stringResource(R.string.terug)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                stringResource(R.string.placeholder_komt, fase),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PlaceholderPreview() {
    DocuMindTheme { PlaceholderScherm(R.string.documenten, fase = 3, onTerug = {}) }
}
