package nl.documind.app.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import nl.documind.app.R

/** Extra hoogte boven de pil, als daar de voorleesbalk staat. */
val LocalBovenPil = compositionLocalOf { 0.dp }

/** Ruimte die lijsten en meldingen onderaan vrijhouden, zodat niets achter de zwevende pil verdwijnt. */
val RuimteVoorPil: Dp @Composable get() = 88.dp + LocalBovenPil.current

private val PilHoogte = 64.dp

/** Eén pictogram in de pil. */
class PilItem(@param:DrawableRes val icoon: Int, val naam: String, val gekozen: Boolean, val onClick: () -> Unit)

/**
 * Zwevende navigatie: een afgeronde pil met vier pictogrammen en in het midden een plusknop, even groot als de andere maar in de hoofdkleur.
 * Alleen de pil vangt tikken op; daaromheen tik je gewoon op wat eronder ligt.
 */
@Composable
fun PilBalk(items: List<PilItem>, plusNaam: String, onPlus: () -> Unit, modifier: Modifier = Modifier) {
    val helft = items.size / 2
    val kleuren = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(PilHoogte / 2),
        color = kleuren.surfaceContainerHigh,
        border = BorderStroke(1.dp, kleuren.outlineVariant),
        shadowElevation = 4.dp,
        modifier = modifier.fillMaxWidth().height(PilHoogte),
    ) {
        Row(horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            items.take(helft).forEach { PilTab(it) }
            PilKnop(R.drawable.ic_pil_plus, plusNaam, kleuren.primary, kleuren.onPrimary, Modifier.clickable(role = Role.Button, onClick = onPlus))
            items.drop(helft).forEach { PilTab(it) }
        }
    }
}

@Composable
private fun PilTab(item: PilItem) {
    val kleuren = MaterialTheme.colorScheme
    PilKnop(
        item.icoon, item.naam,
        vlak = if (item.gekozen) kleuren.secondaryContainer else kleuren.surfaceContainerHigh,
        kleur = if (item.gekozen) kleuren.onSecondaryContainer else kleuren.onSurfaceVariant,
        Modifier.selectable(selected = item.gekozen, role = Role.Tab, onClick = item.onClick),
    )
}

/** Eén vak in de pil; [modifier] maakt het tikbaar. */
@Composable
private fun PilKnop(@DrawableRes icoon: Int, naam: String, vlak: Color, kleur: Color, modifier: Modifier) {
    Box(
        Modifier.size(width = 56.dp, height = 48.dp).clip(RoundedCornerShape(16.dp)).background(vlak).then(modifier).semantics { contentDescription = naam },
        contentAlignment = Alignment.Center,
    ) { Icon(painterResource(icoon), contentDescription = null, tint = kleur, modifier = Modifier.size(24.dp)) }
}
