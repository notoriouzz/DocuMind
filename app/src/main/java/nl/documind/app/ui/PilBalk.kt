package nl.documind.app.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Extra hoogte boven de pil, als daar de voorleesbalk staat. */
val LocalBovenPil = compositionLocalOf { 0.dp }

/** Ruimte die lijsten en meldingen onderaan vrijhouden, zodat niets achter de zwevende pil verdwijnt. */
val RuimteVoorPil: Dp @Composable get() = 88.dp + LocalBovenPil.current

private val PilHoogte = 64.dp
private val PlusUitsteek = 14.dp

/** Eén pictogram in de pil. */
class PilItem(@param:DrawableRes val icoon: Int, val naam: String, val gekozen: Boolean, val onClick: () -> Unit)

/**
 * Zwevende navigatie: een afgeronde pil met vier pictogrammen en in het midden een plusknop die er iets bovenuit steekt.
 * Alleen de pil en de plus vangen tikken op; daaromheen tik je gewoon op wat eronder ligt.
 */
@Composable
fun PilBalk(items: List<PilItem>, plusNaam: String, onPlus: () -> Unit, modifier: Modifier = Modifier) {
    val helft = items.size / 2
    // Box zonder klik-modifier: lege stukken laten tikken door naar het scherm eronder
    Box(modifier.fillMaxWidth().height(PilHoogte + PlusUitsteek)) {
        Surface(
            shape = RoundedCornerShape(PilHoogte / 2),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shadowElevation = 4.dp,
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(PilHoogte),
        ) {
            Row(horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                items.take(helft).forEach { PilKnop(it) }
                Spacer(Modifier.width(64.dp)) // plek voor de plus
                items.drop(helft).forEach { PilKnop(it) }
            }
        }
        // Plus: steekt iets boven de pil uit
        Box(
            Modifier.align(Alignment.TopCenter)
                .padding(top = 4.dp)
                .size(56.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.primary)
                .selectable(selected = false, role = Role.Button, onClick = onPlus)
                .semantics { contentDescription = plusNaam },
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(nl.documind.app.R.drawable.ic_pil_plus), contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(30.dp))
        }
    }
}

@Composable
private fun PilKnop(item: PilItem) {
    Box(
        Modifier.size(width = 56.dp, height = 48.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (item.gekozen) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
            .selectable(selected = item.gekozen, role = Role.Tab, onClick = item.onClick)
            .semantics { contentDescription = item.naam },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(item.icoon), contentDescription = null,
            tint = if (item.gekozen) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp),
        )
    }
}
