package nl.documind.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.Hyphens

internal val NEDERLANDS = LocaleList("nl")

/** Staat de letter in Android zo groot dat naast elkaar niet meer past? Dan onder elkaar. */
@Composable
fun groteLetters(): Boolean = LocalDensity.current.fontScale > 1.3f

/** Bij grote letters lange woorden netjes afbreken ("Omgevings-besluit"), in plaats van op een willekeurige plek. */
@Composable
fun TextStyle.metAfbreken(): TextStyle = if (groteLetters()) copy(hyphens = Hyphens.Auto, localeList = NEDERLANDS) else this
