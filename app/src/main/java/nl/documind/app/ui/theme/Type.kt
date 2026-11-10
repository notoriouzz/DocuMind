package nl.documind.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Tekststijlen van DocuMind.
// Basis: de standaard Material 3-tekststijlen met het systeemlettertype
// (geen gedownload lettertype: dat zou Google Play-services vragen).
// Aanpassingen: koppen iets zwaarder, leesbare tekst met meer regelafstand
// omdat de app veel lange teksten toont.
private val base = Typography()

val Typography = base.copy(
    headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.SemiBold),
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    bodyLarge = base.bodyLarge.copy(lineHeight = 26.sp),
    bodyMedium = base.bodyMedium.copy(lineHeight = 22.sp),
)
