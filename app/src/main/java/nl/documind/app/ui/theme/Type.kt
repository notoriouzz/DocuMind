package nl.documind.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Tekststijlen van DocuMind. Titels in de klassieke letter van de telefoon (Noto Serif), de rest in het systeemlettertype.
// Geen gedownload lettertype: dat zou Google Play-services vragen.
// Leesbare tekst krijgt meer regelafstand, omdat de app veel lange teksten toont.
private val base = Typography()
private fun TextStyle.klassiek() = copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Normal)

val Typography = base.copy(
    headlineLarge = base.headlineLarge.klassiek(),
    headlineMedium = base.headlineMedium.klassiek(),
    headlineSmall = base.headlineSmall.klassiek(),
    titleLarge = base.titleLarge.klassiek(),
    titleMedium = base.titleMedium.klassiek(),
    bodyLarge = base.bodyLarge.copy(lineHeight = 26.sp),
    bodyMedium = base.bodyMedium.copy(lineHeight = 22.sp),
)
