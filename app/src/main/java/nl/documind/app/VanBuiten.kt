package nl.documind.app

import android.content.Intent
import android.net.Uri
import androidx.core.content.IntentCompat

/** Wat een andere app doorgeeft via "Openen met" of "Delen": bestanden, of anders een stuk tekst. */
data class VanBuiten(val bestanden: List<Uri> = emptyList(), val tekst: String? = null, val titel: String? = null) {
    /** Alleen een webadres: de app heeft geen internet en kan die pagina dus niet ophalen. */
    val alleenLink get() = tekst != null && LINK.matches(tekst.trim())

    companion object {
        private val LINK = Regex("https?://\\S+")

        fun uit(intent: Intent, eigenPakket: String): VanBuiten? {
            val uris = when (intent.action) {
                Intent.ACTION_VIEW -> listOfNotNull(intent.data)
                Intent.ACTION_SEND -> listOfNotNull(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java))
                Intent.ACTION_SEND_MULTIPLE -> IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
                else -> return null
            }
                // Een andere app mag DocuMind niet zijn eigen privébestanden laten openen
                .filter { it.scheme == "content" && it.authority?.startsWith(eigenPakket) != true }
            if (uris.isNotEmpty()) return VanBuiten(uris)
            val tekst = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()?.takeIf { it.isNotBlank() } ?: return null
            return VanBuiten(tekst = tekst, titel = intent.getStringExtra(Intent.EXTRA_SUBJECT))
        }
    }
}
