package nl.documind.app.pdf

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.RectF
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.Size
import androidx.core.graphics.createBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

/**
 * Houdt één geopende PDF vast om pagina's te tekenen.
 * PdfRenderer kan maar één pagina tegelijk openen; het [slot] zorgt dat dat nooit tegelijk gebeurt.
 * Altijd [sluit] aanroepen als het document niet meer nodig is.
 */
class PdfLezer private constructor(
    private val pfd: ParcelFileDescriptor,
    private val renderer: PdfRenderer,
) {
    private val slot = Mutex()
    private var gesloten = false

    val aantalPaginas: Int get() = renderer.pageCount

    /**
     * Breedte en hoogte (in PDF-punten) van één pagina, voor de juiste verhoudingen in de lijst.
     * Het slot geldt per pagina, zodat tekenen tussendoor gewoon door kan gaan.
     */
    suspend fun paginaMaat(index: Int): Size? = withContext(Dispatchers.IO) {
        slot.withLock {
            if (gesloten) null else runCatching { renderer.openPage(index).use { Size(it.width, it.height) } }.getOrNull()
        }
    }

    /** Tekent pagina [index] als afbeelding van [breedtePx] pixels breed (wit papier). */
    suspend fun teken(index: Int, breedtePx: Int): Bitmap? = withContext(Dispatchers.IO) {
        slot.withLock {
            if (gesloten) return@withLock null
            runCatching {
                renderer.openPage(index).use { pagina ->
                    val hoogte = (breedtePx.toLong() * pagina.height / pagina.width).toInt().coerceAtLeast(1)
                    createBitmap(breedtePx, hoogte).also {
                        it.eraseColor(Color.WHITE)
                        pagina.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    }
                }
            }.getOrNull()
        }
    }

    /**
     * Plekken van [woorden] op pagina [index], in PDF-punten (0,0 = linksboven), om te markeren.
     * Gebruikt de zoekfunctie van Android zelf (hoofdletters maken niet uit).
     */
    suspend fun treffers(index: Int, woorden: List<String>): List<RectF> = withContext(Dispatchers.IO) {
        if (woorden.isEmpty()) return@withContext emptyList()
        slot.withLock {
            if (gesloten) return@withLock emptyList()
            runCatching {
                renderer.openPage(index).use { pagina ->
                    woorden.flatMap { w -> pagina.searchText(w).flatMap { it.bounds } }
                }
            }.getOrDefault(emptyList())
        }
    }

    /** Zoals [treffers], maar per woord apart (om elk woord een eigen kleur te kunnen geven). Opent de pagina één keer. */
    suspend fun treffersPerWoord(index: Int, woorden: List<String>): Map<String, List<RectF>> = withContext(Dispatchers.IO) {
        if (woorden.isEmpty()) return@withContext emptyMap()
        slot.withLock {
            if (gesloten) return@withLock emptyMap()
            runCatching {
                renderer.openPage(index).use { pagina ->
                    woorden.associateWith { w -> pagina.searchText(w).flatMap { it.bounds } }
                }
            }.getOrDefault(emptyMap())
        }
    }

    /** Sluit de PDF; wacht tot een lopende tekenopdracht klaar is. */
    suspend fun sluit() = slot.withLock {
        if (!gesloten) {
            gesloten = true
            runCatching { renderer.close() }
            runCatching { pfd.close() }
        }
    }

    companion object {
        fun open(bestand: File): PdfLezer {
            val pfd = ParcelFileDescriptor.open(bestand, ParcelFileDescriptor.MODE_READ_ONLY)
            return try {
                PdfLezer(pfd, PdfRenderer(pfd))
            } catch (e: Exception) {
                pfd.close()
                throw e
            }
        }

        /** Breedte afronden op stappen van 64 px, zodat kleine verschillen dezelfde cache gebruiken. */
        fun afgerondeBreedte(px: Float): Int = ((px / 64f).roundToInt().coerceAtLeast(1)) * 64
    }
}
