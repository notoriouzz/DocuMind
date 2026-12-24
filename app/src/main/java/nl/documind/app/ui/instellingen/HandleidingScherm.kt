package nl.documind.app.ui.instellingen

import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import nl.documind.app.R

/** Titel en uitleg per onderdeel. Nieuwe functie in de app? Dan hier een regel erbij. */
private val HANDLEIDING = listOf(
    R.string.hulp_documenten to R.string.hulp_documenten_tekst,
    R.string.hulp_delen to R.string.hulp_delen_tekst,
    R.string.hulp_papier to R.string.hulp_papier_tekst,
    R.string.hulp_lezen to R.string.hulp_lezen_tekst,
    R.string.hulp_aantekeningen to R.string.hulp_aantekeningen_tekst,
    R.string.hulp_voorlezen to R.string.hulp_voorlezen_tekst,
    R.string.hulp_zoeken to R.string.hulp_zoeken_tekst,
    R.string.hulp_model to R.string.hulp_model_tekst,
    R.string.hulp_vragen to R.string.hulp_vragen_tekst,
    R.string.hulp_talen to R.string.hulp_talen_tekst,
    R.string.hulp_samenvatten to R.string.hulp_samenvatten_tekst,
    R.string.hulp_flashcards to R.string.hulp_flashcards_tekst,
    R.string.hulp_quiz to R.string.hulp_quiz_tekst,
    R.string.hulp_quizlet to R.string.hulp_quizlet_tekst,
    R.string.hulp_privacy to R.string.hulp_privacy_tekst,
)

/** Korte uitleg per onderdeel (Instellingen → Hulp). */
@Composable
fun HandleidingScherm(onTerug: () -> Unit) {
    UitklapScherm(stringResource(R.string.handleiding), stringResource(R.string.handleiding_intro), onTerug) {
        items(HANDLEIDING, key = { it.first }) { (titel, tekst) ->
            Uitklapkaart(stringResource(titel)) {
                Text(stringResource(tekst), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
