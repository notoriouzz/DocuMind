package nl.documind.app.ocr

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.graphics.createBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Leest een pagina in elke taal die meegeleverd is, met de letters die alleen in die taal voorkomen. */
@RunWith(AndroidJUnit4::class)
class TesseractOcrTest {
    private fun pagina(tekst: String): Bitmap = createBitmap(1600, 900).also { b ->
        b.eraseColor(Color.WHITE)
        val verf = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply { textSize = 48f; color = Color.BLACK }
        Canvas(b).apply { translate(100f, 100f); StaticLayout.Builder.obtain(tekst, 0, tekst.length, verf, 1400).build().draw(this) }
    }

    @Test
    fun leestVijfTalen() = TesseractOcr(InstrumentationRegistry.getInstrumentation().targetContext).use { ocr ->
        for (tekst in listOf(
            "Wij hebben uw aanvraag ontvangen en geven u binnen acht weken een reactie op het verzoek.",
            "We have received your request and you will get an answer from the council within eight weeks.",
            "Die Straße wird für die Bauarbeiten gesperrt. Bitte überprüfen Sie, ob Sie Ihr Auto früher wegfahren müssen.",
            "Nous avons bien reçu votre demande et vous répondrons dès que possible. Votre dossier a été complété.",
            "Hemos recibido su solicitud y le daremos una respuesta el próximo año. La señora Muñoz está en la oficina mañana.",
            "Na de andere talen leest hij het Nederlands weer goed, ook met een trema: de reünie van de coöperatie.",
        )) assertEquals(tekst, ocr.herken(pagina(tekst)).replace(Regex("\\s+"), " "))
    }
}
