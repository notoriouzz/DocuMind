package nl.documind.app.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.documind.app.R

// Bouwstenen van de stijl Papier: regels met een dunne lijn eronder, en vlakke kaarten met een rand.

/** Tikbare regel: pictogram, titel, eventueel uitleg en een [aantal], en een pijltje. [aantalNaam] is wat een schermlezer zegt. */
@Composable
fun Regel(@DrawableRes icoon: Int, titel: String, aantal: Int? = null, aantalNaam: String = "", uitleg: String? = null, onClick: () -> Unit) {
    val grijs = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(painterResource(icoon), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
        Column(Modifier.weight(1f)) {
            Text(titel, style = MaterialTheme.typography.titleMedium.metAfbreken(), maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (uitleg != null) Text(uitleg, style = MaterialTheme.typography.bodyMedium, color = grijs)
        }
        if (aantal != null) Text("$aantal", style = MaterialTheme.typography.bodyMedium, color = grijs, modifier = Modifier.semantics { contentDescription = aantalNaam })
        Icon(painterResource(R.drawable.ic_verder), contentDescription = null, tint = grijs, modifier = Modifier.size(20.dp))
    }
    Lijn()
}

/** Dunne lijn tussen regels. */
@Composable
fun Lijn() = HorizontalDivider(Modifier.padding(horizontal = 16.dp))

/** Klein kopje boven een groep regels, met rechts eventueel een [knop]. */
@Composable
fun Kopje(tekst: String, knop: String? = null, onKnop: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            tekst, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (knop != null) TextButton(onClick = onKnop) { Text(knop) }
    }
}

/** Vlakke kaart met een dunne rand; zonder [onClick] niet tikbaar. [onLang] = lang drukken, [langNaam] is wat een schermlezer daarbij zegt. */
@Composable
fun Kaart(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, onLang: (() -> Unit)? = null, langNaam: String? = null, inhoud: @Composable ColumnScope.() -> Unit) {
    val kleuren = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    val rand = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    val tik = if (onClick == null) Modifier else Modifier.clip(CardDefaults.outlinedShape)
        .combinedClickable(role = Role.Button, onLongClickLabel = langNaam, onLongClick = onLang, onClick = onClick)
    OutlinedCard(modifier.fillMaxWidth().then(tik), colors = kleuren, border = rand, content = inhoud)
}

/** Kaart bovenaan een hoofdscherm met één ronde knop voor wat je het vaakst doet. */
@Composable
fun Uitgelicht(
    onClick: () -> Unit, @DrawableRes knopIcoon: Int, knopNaam: String, onKnop: () -> Unit, metKnop: Boolean = true,
    onLang: (() -> Unit)? = null, langNaam: String? = null, inhoud: @Composable ColumnScope.() -> Unit,
) {
    Kaart(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp), onClick, onLang, langNaam) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp), content = inhoud)
            if (metKnop) FilledIconButton(onClick = onKnop, modifier = Modifier.size(52.dp)) {
                Icon(painterResource(knopIcoon), contentDescription = knopNaam, modifier = Modifier.size(26.dp))
            }
        }
    }
}
