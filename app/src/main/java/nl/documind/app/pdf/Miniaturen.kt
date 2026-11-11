package nl.documind.app.pdf

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import androidx.core.graphics.createBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

/**
 * Kleine afbeeldingen van pagina 1 voor de documentenlijst.
 * - Eerst in het geheugen (snel), dan als PNG in de cache-map (overleeft herstart),
 *   anders opnieuw tekenen met PdfRenderer.
 * - Maximaal 2 tegelijk tekenen, zodat scrollen soepel blijft.
 * De cache mag Android zelf opruimen; dan worden ze gewoon opnieuw gemaakt.
 */
class Miniaturen(private val cacheMap: File) {

    private val geheugen = object : LruCache<String, Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }
    private val tekenSlot = Semaphore(2)

    suspend fun haal(hash: String, pdf: File): Bitmap? = withContext(Dispatchers.IO) {
        geheugen.get(hash) ?: run {
            val png = File(cacheMap, "$hash.png")
            val bitmap = (if (png.exists()) BitmapFactory.decodeFile(png.path) else null)
                ?: tekenSlot.withPermit { teken(pdf) }?.also { bewaar(it, png) }
            bitmap?.also { geheugen.put(hash, it) }
        }
    }

    fun verwijder(hash: String) {
        geheugen.remove(hash)
        File(cacheMap, "$hash.png").delete()
    }

    /** Ruimte die de opgeslagen miniaturen innemen, in bytes. */
    suspend fun grootte(): Long = withContext(Dispatchers.IO) {
        cacheMap.listFiles()?.sumOf { it.length() } ?: 0L
    }

    /** Alle miniaturen weggooien; ze worden vanzelf opnieuw gemaakt als ze nodig zijn. */
    suspend fun wisAlles() = withContext(Dispatchers.IO) {
        geheugen.evictAll()
        cacheMap.listFiles()?.forEach { it.delete() }
    }

    private fun teken(pdf: File): Bitmap? = runCatching {
        ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                renderer.openPage(0).use { pagina ->
                    val hoogte = (BREEDTE_PX * pagina.height / pagina.width.toFloat()).roundToInt().coerceIn(1, BREEDTE_PX * 3)
                    createBitmap(BREEDTE_PX, hoogte).also {
                        it.eraseColor(Color.WHITE) // PDF-pagina's zijn doorzichtig; wit eronder
                        pagina.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    }
                }
            }
        }
    }.getOrNull()

    private fun bewaar(bitmap: Bitmap, png: File) {
        runCatching {
            png.parentFile?.mkdirs()
            png.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    private companion object {
        const val BREEDTE_PX = 200
    }
}
