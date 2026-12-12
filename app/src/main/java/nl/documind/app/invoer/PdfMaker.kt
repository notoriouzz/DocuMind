package nl.documind.app.invoer

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.StyleSpan
import nl.documind.app.rag.Kop
import java.io.File
import kotlin.math.sqrt

/** Zet de blokken van een document op A4-pagina's en bewaart dat als PDF met echte, doorzoekbare tekst. */
class PdfMaker private constructor() {
    private val pdf = PdfDocument()
    private var pagina: PdfDocument.Page? = null
    private var aantal = 0
    private var y = BOVEN
    private val koppen = mutableListOf<Kop>()
    private val lijn = Paint().apply { color = Color.rgb(170, 170, 170); style = Paint.Style.STROKE; strokeWidth = 0.6f }

    /** Opent zo nodig een nieuwe pagina. */
    private fun doek() = (pagina ?: pdf.startPage(PdfDocument.PageInfo.Builder(BREEDTE, HOOGTE, ++aantal).create()).also { pagina = it; y = BOVEN }).canvas

    private fun sluitPagina() {
        pagina?.let { pdf.finishPage(it) }
        pagina = null
        y = BOVEN
    }

    private fun verf(grootte: Float, vet: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        textSize = grootte
        typeface = if (vet) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        fontFeatureSettings = "'liga' 0, 'clig' 0" // anders wordt "fi" één teken en vindt zoeken het woord niet
    }

    private fun opmaak(loops: List<Loop>) = SpannableStringBuilder().apply {
        for (l in loops) {
            val van = length
            append(l.tekst.replace(WEG, "").replace(SPATIE, " "))
            val stijl = (if (l.vet) Typeface.BOLD else 0) or (if (l.cursief) Typeface.ITALIC else 0)
            if (stijl != 0 && length > van) setSpan(StyleSpan(stijl), van, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        while (isNotEmpty() && last().isWhitespace()) delete(length - 1, length)
    }

    private fun indeling(t: CharSequence, van: Int, tot: Int, verf: TextPaint, breedte: Float): StaticLayout =
        StaticLayout.Builder.obtain(t, van, tot, verf, breedte.toInt().coerceAtLeast(8)).setIncludePad(false).setLineSpacing(0f, 1.2f).build()

    /** Tekst met zijn regels, waarvan al een deel getekend kan zijn. */
    private inner class Lopend(val tekst: CharSequence, val verf: TextPaint, val breedte: Float) {
        private val heel = indeling(tekst, 0, tekst.length, verf, breedte)
        private var regel = 0
        val klaar get() = regel >= heel.lineCount
        val hoogte get() = (heel.height - (if (klaar) heel.height else heel.getLineTop(regel))).toFloat()

        /** Tekent zoveel regels als er in [ruimte] passen en geeft de gebruikte hoogte. [minstensEen]: ook als het niet past. */
        fun teken(x: Float, boven: Float, ruimte: Float, minstensEen: Boolean): Float {
            val begin = regel
            while (!klaar && heel.getLineBottom(regel) - heel.getLineTop(begin) <= ruimte) regel++
            if (regel == begin && minstensEen && !klaar) regel++
            if (regel == begin) return 0f
            // Alleen deze regels opmaken: zou de hele tekst met een uitsnede getekend worden, dan staat hij dubbel in de PDF
            val van = heel.getLineStart(begin)
            var tot = heel.getLineEnd(regel - 1)
            if (tot > van && tekst[tot - 1] == '\n') tot--
            val c = doek()
            c.save()
            c.translate(x, boven)
            indeling(tekst, van, tot, verf, breedte).draw(c)
            c.restore()
            return (heel.getLineBottom(regel - 1) - heel.getLineTop(begin)).toFloat()
        }
    }

    private fun alinea(a: Blok.Alinea) {
        val tekst = opmaak(a.tekst)
        if (tekst.isBlank()) return
        val titel = a.kop == Blok.TITEL
        val grootte = if (titel) 24f else GROOTTES[a.kop]
        val x = LINKS + (a.inspringen.coerceAtMost(6) * 16f)
        val l = Lopend(tekst, verf(grootte, vet = a.kop != 0), BREEDTE - RECHTS - x)
        if (a.kop != 0) {
            if (y > BOVEN) y += 10f
            // Een kop niet los onderaan de pagina laten staan
            if (y > BOVEN && y + l.hoogte + 50f > ONDER) sluitPagina()
        }
        var eerste = true
        while (!l.klaar) {
            doek()
            val hoogte = l.teken(x, y, ONDER - y, minstensEen = y <= BOVEN)
            if (hoogte > 0f && eerste) {
                if (a.kop > 0) koppen += Kop((a.kop + 2).coerceAtMost(6), tekst.toString().replace(Regex("""\s+"""), " ").trim(), aantal - 1)
                eerste = false
            }
            y += hoogte
            if (!l.klaar) sluitPagina()
        }
        y += if (a.kop != 0) 5f else if (a.inspringen > 0) 3f else 7f
    }

    private fun tabel(t: Blok.Tabel) {
        val kolommen = t.rijen.maxOf { r -> r.sumOf { it.breedte } }.coerceAtMost(60)
        val grootte = if (kolommen <= 4) 9.5f else if (kolommen <= 8) 8f else 6.5f
        // Bredere kolommen voor meer tekst, maar niet recht evenredig: anders wordt een smalle kolom onleesbaar
        val gewicht = DoubleArray(kolommen) { 3.0 }
        for (r in t.rijen) {
            var k = 0
            for (c in r) {
                val lengte = c.tekst.sumOf { it.tekst.length }.toDouble() / c.breedte
                for (i in k until minOf(k + c.breedte, kolommen)) gewicht[i] = maxOf(gewicht[i], sqrt(lengte.coerceIn(9.0, 200.0)))
                k += c.breedte
            }
        }
        val punt = (BREEDTE - LINKS - RECHTS) / gewicht.sum()
        val verf = verf(grootte)
        if (y > BOVEN) y += 3f
        for (r in t.rijen) {
            var k = 0
            var x = LINKS
            val cellen = r.mapNotNull { c ->
                if (k >= kolommen) return@mapNotNull null
                val breedte = (gewicht.slice(k until minOf(k + c.breedte, kolommen)).sum() * punt).toFloat()
                k += c.breedte
                (x to Lopend(opmaak(c.tekst), verf, breedte - 2 * RAND)).also { x += breedte }
            }
            val hoogte = cellen.maxOfOrNull { it.second.hoogte } ?: continue
            if (y > BOVEN && y + hoogte + 2 * RAND > ONDER && hoogte + 2 * RAND <= ONDER - BOVEN) sluitPagina()
            do { // een rij die langer is dan een pagina loopt door
                if (y > BOVEN && ONDER - y < 30f) sluitPagina()
                val c = doek()
                val gebruikt = cellen.maxOf { (cx, l) -> l.teken(cx + RAND, y + RAND, ONDER - y - 2 * RAND, minstensEen = true) }
                for ((cx, l) in cellen) c.drawRect(RectF(cx, y, cx + l.breedte + 2 * RAND, y + gebruikt + 2 * RAND), lijn)
                y += gebruikt + 2 * RAND
                val rest = cellen.any { !it.second.klaar }
                if (rest) sluitPagina()
            } while (rest)
        }
        y += 8f
    }

    private fun afbeelding(bytes: ByteArray) {
        val maat = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, maat)
        if (maat.outWidth < 16 || maat.outHeight < 16) return // onbekend soort, of een onzichtbaar hulpplaatje
        val schaal = minOf(0.75f, (BREEDTE - LINKS - RECHTS) / maat.outWidth, (ONDER - BOVEN) / maat.outHeight) // 96 beeldpunten = 72 punten
        val breedte = maat.outWidth * schaal
        val hoogte = maat.outHeight * schaal
        val opties = BitmapFactory.Options().apply {
            inSampleSize = Integer.highestOneBit((maat.outWidth / (breedte * 3)).toInt().coerceAtLeast(1)) // ± 200 punten per inch is scherp genoeg
        }
        val beeld: Bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opties) ?: return
        if (y + hoogte > ONDER) sluitPagina()
        doek().drawBitmap(beeld, null, RectF(LINKS, y, LINKS + breedte, y + hoogte), Paint(Paint.FILTER_BITMAP_FLAG))
        y += hoogte + 8f
    }

    companion object {
        private const val BREEDTE = 595
        private const val HOOGTE = 842
        private const val LINKS = 56f
        private const val RECHTS = 56f
        private const val BOVEN = 56f
        private const val ONDER = 786f
        private const val RAND = 4f
        /** Gewone tekst en kop 1 t/m 6. */
        private val GROOTTES = floatArrayOf(11f, 20f, 16f, 13.5f, 12f, 11f, 11f)
        /** Onzichtbare tekens: zacht afbreekstreepje, nulbreedte en besturingstekens. */
        private val WEG = Regex("""[\u00AD\u200B-\u200F\u2060\uFEFF\u0000-\u0009\u000B-\u001F]""")
        private val SPATIE = Regex("""[\u00A0\u2000-\u200A\u202F]""")

        /** @return de koppen met hun pagina (0 = eerste), voor de inhoudsopgave. */
        fun maak(blokken: List<Blok>, uit: File): List<Kop> {
            val m = PdfMaker()
            try {
                for (b in blokken) when (b) {
                    is Blok.Alinea -> m.alinea(b)
                    is Blok.Tabel -> m.tabel(b)
                    is Blok.Afbeelding -> m.afbeelding(b.bytes)
                    Blok.NieuwePagina -> m.sluitPagina()
                }
                m.sluitPagina()
                uit.outputStream().buffered().use { m.pdf.writeTo(it) }
                return m.koppen
            } finally {
                m.pagina?.let { m.pdf.finishPage(it) }
                m.pdf.close()
            }
        }
    }
}
