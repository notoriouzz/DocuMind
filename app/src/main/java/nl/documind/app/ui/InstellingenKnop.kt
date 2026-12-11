package nl.documind.app.ui

import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import nl.documind.app.R

/** Tandwiel rechtsboven op elk hoofdscherm (tabblad). */
@Composable
fun InstellingenKnop(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(painterResource(R.drawable.ic_instellingen), contentDescription = stringResource(R.string.instellingen))
    }
}
