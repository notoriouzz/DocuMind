package nl.documind.app.pdf

import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import java.io.File

/** Snelle controle van een PDF-bestand met de ingebouwde PdfRenderer van Android. */
object PdfInfo {

    sealed interface Resultaat {
        data class Ok(val aantalPaginas: Int) : Resultaat
        /** Beveiligd met een wachtwoord. */
        data object Beveiligd : Resultaat
        /** Geen geldige PDF of beschadigd. */
        data object Onleesbaar : Resultaat
    }

    fun lees(bestand: File): Resultaat = try {
        ParcelFileDescriptor.open(bestand, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                if (renderer.pageCount > 0) Resultaat.Ok(renderer.pageCount) else Resultaat.Onleesbaar
            }
        }
    } catch (_: SecurityException) {
        Resultaat.Beveiligd
    } catch (_: Exception) {
        Resultaat.Onleesbaar
    }
}
