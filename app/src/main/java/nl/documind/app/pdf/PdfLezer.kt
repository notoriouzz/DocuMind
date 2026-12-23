package nl.documind.app.pdf

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Point
import android.graphics.RectF
import android.graphics.pdf.PdfRenderer
import android.graphics.pdf.models.selection.SelectionBoundary
import android.os.ParcelFileDescriptor
import android.util.Size
import androidx.core.graphics.createBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

/** De woorden van een zin, gesplitst op witruimte. Voorlezen en markeren tellen allebei zo. */
fun String.woorden(): List<String> = split(Regex("\\s+")).filter { it.isNotEmpty() }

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

    /** De tekst van pagina [index] vanaf het begin tot en met het punt [x], [y] (PDF-punten); null = daar staat geen tekst. */
    suspend fun tekstTot(index: Int, x: Float, y: Float): String? = withContext(Dispatchers.IO) {
        slot.withLock {
            if (gesloten) return@withLock null
            runCatching {
                renderer.openPage(index).use { pagina ->
                    pagina.selectContent(SelectionBoundary(0), SelectionBoundary(Point(x.roundToInt(), y.roundToInt())))
                        ?.selectedTextContents?.joinToString("\n") { it.text }?.ifBlank { null }
                }
            }.getOrNull()
        }
    }

    /** Waar een voorgelezen zin staat: [vlakken] per regel, en per woord (leeg = niet gevonden). */
    class ZinPlek(val vlakken: List<RectF>, val perWoord: List<List<RectF>>)

    /**
     * Plek van een voorgelezen [zin] op pagina [index] (in PDF-punten), voor het markeren tijdens voorlezen.
     * De zin wordt in groepjes van hoogstens 4 woorden gezocht, steeds ná het vorige stukje (leesvolgorde);
     * lukt een groepje niet (bijv. over een regeleinde heen), dan met minder woorden. [vanaf] = einde van de vorige zin.
     */
    suspend fun zinPlek(index: Int, zin: String, vanaf: RectF?): ZinPlek = withContext(Dispatchers.IO) {
        val woorden = zin.woorden()
        val niets = ZinPlek(emptyList(), emptyList())
        slot.withLock {
            if (gesloten) return@withLock niets
            runCatching {
                renderer.openPage(index).use { pagina ->
                    val uit = mutableListOf<RectF>()
                    val perWoord = MutableList(woorden.size) { emptyList<RectF>() }
                    var vorige = vanaf
                    var i = 0
                    while (i < woorden.size) {
                        var n = minOf(4, woorden.size - i)
                        while (n >= 1) {
                            val term = woorden.subList(i, i + n).joinToString(" ")
                            val treffer = pagina.searchText(term).firstOrNull { m ->
                                m.bounds.isNotEmpty() && naVorige(m.bounds.first(), vorige, alleenDichtbij = n == 1 && vorige != null)
                            }
                            if (treffer != null) {
                                uit += treffer.bounds
                                // Binnen het groepje elk woord apart, van links naar rechts ("de" staat ook in "beide")
                                var vorigWoord: RectF? = null
                                for (w in i until i + n) {
                                    perWoord[w] = if (n == 1) treffer.bounds else pagina.searchText(woorden[w]).map { it.bounds }.firstOrNull { b ->
                                        b.isNotEmpty() && treffer.bounds.any { it.contains(b.first().centerX(), b.first().centerY()) } && naVorige(b.first(), vorigWoord, alleenDichtbij = false)
                                    }.orEmpty()
                                    vorigWoord = perWoord[w].lastOrNull() ?: vorigWoord
                                }
                                vorige = treffer.bounds.last()
                                break
                            }
                            n--
                        }
                        i += maxOf(n, 1) // niet gevonden → woord overslaan
                    }
                    ZinPlek(voegRegelsSamen(uit), perWoord)
                }
            }.getOrDefault(niets)
        }
    }

    /** Vlakken op dezelfde regel worden één vlak, zodat er geen gaatjes tussen de woorden zitten. */
    private fun voegRegelsSamen(vlakken: List<RectF>): List<RectF> {
        val uit = mutableListOf<RectF>()
        for (r in vlakken) {
            val v = uit.lastOrNull()
            if (v != null && kotlin.math.abs(r.centerY() - v.centerY()) < v.height() / 2 && r.left >= v.left) {
                v.union(r)
            } else uit += RectF(r)
        }
        return uit
    }

    /** Komt [r] in leesvolgorde na [v]? Losse woorden ("de") alleen als ze vlak erna staan (hoogstens 3 regels). */
    private fun naVorige(r: RectF, v: RectF?, alleenDichtbij: Boolean): Boolean {
        if (v == null) return true
        val regel = v.height().coerceAtLeast(1f)
        val zelfdeRegel = kotlin.math.abs(r.centerY() - v.centerY()) < regel / 2
        val later = (zelfdeRegel && r.left >= v.right - 2f) || r.top > v.centerY()
        return later && (!alleenDichtbij || r.top - v.bottom < 3 * regel)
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
