package nl.documind.app.invoer

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.Rect
import androidx.core.net.toUri
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream

/**
 * Maakt van foto's een PDF, één foto per pagina. De tekst komt er later bij met OCR, net als bij een scan.
 * Zelf geschreven PDF: de `PdfDocument` van Android bewaart een foto zonder compressie (± 8 MB per pagina), dit als JPEG (± 0,7 MB).
 */
object FotoPdf {
    /** Langste kant in beeldpunten: ± 300 per inch op A4, zoals de OCR het leest. */
    private const val MAX_KANT = 3000
    private const val A4_BREED = 595
    private const val A4_LANG = 842

    /** @throws java.io.IOException als een foto niet te lezen is */
    fun maak(resolver: ContentResolver, fotos: List<Papierfoto>, uit: File) = uit.outputStream().buffered().use { stroom ->
        schrijf(stroom, fotos.size) { i ->
            val s = fotos[i].snede
            // ImageDecoder zet de foto meteen rechtop; de uitsnede geldt voor de foto zoals je hem ziet
            val beeld = ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, fotos[i].uri.toUri())) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                // Verkleinen naar wat er overblijft: een klein stuk houdt zo al zijn scherpte
                val schaal = (MAX_KANT / maxOf(info.size.width * (s.rechts - s.links), info.size.height * (s.onder - s.boven))).coerceAtMost(1f)
                val breed = (info.size.width * schaal).toInt().coerceAtLeast(1)
                val hoog = (info.size.height * schaal).toInt().coerceAtLeast(1)
                if (schaal < 1) decoder.setTargetSize(breed, hoog)
                if (s != Uitsnede()) decoder.crop = Rect((breed * s.links).toInt(), (hoog * s.boven).toInt(), (breed * s.rechts).toInt().coerceIn(1, breed), (hoog * s.onder).toInt().coerceIn(1, hoog))
            }
            val jpeg = ByteArrayOutputStream().also { beeld.compress(Bitmap.CompressFormat.JPEG, 85, it) }.toByteArray()
            Foto(jpeg, beeld.width, beeld.height).also { beeld.recycle() }
        }
    }

    internal class Foto(val jpeg: ByteArray, val breed: Int, val hoog: Int)

    /** Eén foto tegelijk in het geheugen: [foto] wordt per pagina gevraagd. */
    internal fun schrijf(uit: OutputStream, aantal: Int, foto: (Int) -> Foto) {
        var plek = 0
        val begin = IntArray(3 + aantal * 3)
        fun zet(bytes: ByteArray) { uit.write(bytes); plek += bytes.size }
        fun zet(tekst: String) = zet(tekst.toByteArray(Charsets.ISO_8859_1))
        fun onderdeel(nr: Int, inhoud: () -> Unit) { begin[nr] = plek; zet("$nr 0 obj\n"); inhoud(); zet("\nendobj\n") }

        zet("%PDF-1.4\n%\u00E2\u00E3\u00CF\u00D3\n")
        onderdeel(1) { zet("<< /Type /Catalog /Pages 2 0 R >>") }
        onderdeel(2) { zet("<< /Type /Pages /Count $aantal /Kids [${(0 until aantal).joinToString(" ") { "${3 + it * 3} 0 R" }}] >>") }
        repeat(aantal) { i ->
            val nr = 3 + i * 3
            val f = foto(i)
            val b = if (f.breed > f.hoog) A4_LANG else A4_BREED
            val h = (b.toLong() * f.hoog / f.breed).toInt().coerceAtLeast(1)
            val tekening = "q $b 0 0 $h 0 0 cm /F Do Q"
            onderdeel(nr) { zet("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 $b $h] /Contents ${nr + 1} 0 R /Resources << /XObject << /F ${nr + 2} 0 R >> >> >>") }
            onderdeel(nr + 1) { zet("<< /Length ${tekening.length} >>\nstream\n$tekening\nendstream") }
            onderdeel(nr + 2) {
                zet("<< /Type /XObject /Subtype /Image /Width ${f.breed} /Height ${f.hoog} /ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /DCTDecode /Length ${f.jpeg.size} >>\nstream\n")
                zet(f.jpeg)
                zet("\nendstream")
            }
        }
        val tabel = plek
        zet("xref\n0 ${begin.size}\n0000000000 65535 f \n" + begin.drop(1).joinToString("") { "%010d 00000 n \n".format(java.util.Locale.ROOT, it) })
        zet("trailer\n<< /Size ${begin.size} /Root 1 0 R >>\nstartxref\n$tabel\n%%EOF\n")
    }
}
