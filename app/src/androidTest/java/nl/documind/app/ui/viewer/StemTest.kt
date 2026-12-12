package nl.documind.app.ui.viewer

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeNotNull
import org.junit.Test
import org.junit.runner.RunWith

/** De stem werkt met alleen de taalbestanden die in de app zitten (Nederlands en Engels, zie `app/build.gradle.kts`). */
@RunWith(AndroidJUnit4::class)
class StemTest {
    @Test
    fun spreektNederlandsMetEngelseWoordenEnGetallen() = runBlocking<Unit> {
        val stem = IngebouwdeStem.maak(InstrumentationRegistry.getInstrumentation().targetContext)
        assumeNotNull("Stem niet opgehaald (scripts/haal-stem.ps1)", stem)
        val zinnen = listOf("Artikel 12, lid 3.", "De website van het smart grid project.", "De café-eigenaar.")
        val start = System.currentTimeMillis()
        assertEquals(zinnen.size, stem!!.spreek(zinnen, 1f) { _, _ -> })
        Log.i("DocuMindStem", "Gesproken in ${System.currentTimeMillis() - start} ms")
        stem.sluit()
    }
}
