package nl.documind.app.ui.viewer

import android.content.Intent
import android.media.AudioFocusRequest
import android.media.AudioManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import nl.documind.app.DocuMindApp
import nl.documind.app.MainActivity
import nl.documind.app.data.db.DocumentEntity
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Voorlezen met de dienst erbij: pauzeren als ander geluid voorrang krijgt, daarna vanzelf verder bij dezelfde zin. */
@RunWith(AndroidJUnit4::class)
class VoorleesServiceTest {
    @Test
    fun anderGeluidPauzeertEnDaarnaVerderBijDezelfdeZin() = runBlocking<Unit> {
        val inst = InstrumentationRegistry.getInstrumentation()
        val app = inst.targetContext.applicationContext as DocuMindApp
        assumeTrue("Stem niet opgehaald (scripts/haal-stem.ps1)", app.assets.list("stem").orEmpty().isNotEmpty())
        val scherm = inst.startActivitySync(Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        val lezer = app.container.voorlezer
        suspend fun wacht(klopt: (VoorleesStatus) -> Boolean) = withTimeout(15_000) { lezer.status.first(klopt) }
        // Document dat niet bestaat: er is geen tekst, dus meteen aan het einde
        withContext(Dispatchers.Main) { lezer.start(ONBEKEND, "Test", 1, 0) }
        wacht { it.stand == VoorleesStatus.Stand.KLAAR }

        val db = app.container.documentRepository.volgDocumenten().first()
        val document: DocumentEntity? = db.firstOrNull { it.aantalPaginas > 1 }
        assumeTrue("Geen document op de telefoon", document != null)
        val plek = document!!.laatstePagina
        val audio = app.getSystemService(AudioManager::class.java)
        val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setOnAudioFocusChangeListener { }.build()
        try {
            withContext(Dispatchers.Main) { lezer.start(document.id, document.titel, document.aantalPaginas, plek); VoorleesService.start(app) }
            wacht { it.stand == VoorleesStatus.Stand.LEZEN && it.woord >= 0 }
            audio.requestAudioFocus(focus)
            val stil = wacht { it.stand == VoorleesStatus.Stand.GEPAUZEERD }
            audio.abandonAudioFocusRequest(focus)
            val verder = wacht { it.stand == VoorleesStatus.Stand.LEZEN }
            assertEquals(stil.zinNr to stil.pagina, verder.zinNr to verder.pagina)
        } finally {
            withContext(Dispatchers.Main) { lezer.stop() }
            app.container.documentRepository.bewaarLeespositie(document.id, plek)
            scherm.finish()
        }
    }

    private companion object { const val ONBEKEND = -1L }
}
