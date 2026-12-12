package nl.documind.app.invoer

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Word 97–2003 (.doc): een soort mini-schijf met daarin de "stromen" WordDocument en 0Table/1Table.
 * Opzet volgens de openbare beschrijvingen [MS-CFB] en [MS-DOC] van Microsoft.
 *
 * shortcut: leest tekst, koppen en tabellen; vet/cursief, afbeeldingen, noten en automatische nummers niet. Uitbreiden als .doc veel gebruikt wordt.
 */
internal object OudeWordLezer {

    private class Opmaak(val kop: Int = 0, val inTabel: Boolean = false, val rijEinde: Boolean = false, val lijst: Boolean = false)
    /** Opmaak van de alinea die in het bestand op [van] tot [tot] staat. */
    private class Alinea(val van: Int, val tot: Int, val opmaak: Opmaak)
    private class Stukje(val vanaf: Int, val lengte: Int, val plek: Int, val smal: Boolean)

    fun lees(bytes: ByteArray): List<Blok> = try {
        leesOle(Ole(bytes))
    } catch (e: IndexOutOfBoundsException) {
        throw IOException("beschadigd", e)
    } catch (e: IllegalArgumentException) {
        throw IOException("beschadigd", e)
    }

    private fun leesOle(ole: Ole): List<Blok> {
        if (ole.stroom("EncryptedPackage") != null) throw BeveiligdException() // een docx met een wachtwoord
        val doc = ole.stroom("WordDocument") ?: throw IOException("geen Word-document") // bijv. een oud rekenblad
        val vlaggen = doc.getShort(0x0A).toInt()
        if (vlaggen and 0x0100 != 0) throw BeveiligdException()

        if (doc.getShort(0x02).toInt() and 0xFFFF < 0xC1) { // Word 6 en 95: alle tekst staat op één plek
            val van = doc.getInt(0x18)
            return bouw(String(doc.array(), van, doc.getInt(0x1C) - van, Bestandslezer.WINDOWS)) { Opmaak() }
        }
        val tabel = ole.stroom(if (vlaggen and 0x0200 != 0) "1Table" else "0Table") ?: throw IOException("beschadigd")
        val stukken = stukken(tabel, doc.getInt(0x01A2), doc.getInt(0x01A6))
        val tekst = buildString {
            for (st in stukken) append(String(doc.array(), st.plek, if (st.smal) st.lengte else st.lengte * 2, if (st.smal) Bestandslezer.WINDOWS else Charsets.UTF_16LE))
        }.let { it.take(doc.getInt(0x4C).coerceIn(0, it.length)) }
        val alineas = runCatching { alineas(doc, tabel) }.getOrDefault(emptyList()) // zonder opmaak is de tekst nog steeds bruikbaar
        return bouw(tekst) { cp ->
            val st = stukken.last { it.vanaf <= cp }
            val plek = st.plek + (cp - st.vanaf) * if (st.smal) 1 else 2
            alineas.getOrNull(alineas.binarySearch { if (plek < it.van) 1 else if (plek >= it.tot) -1 else 0 })?.opmaak ?: Opmaak()
        }
    }

    private fun bouw(tekst: String, opmaak: (Int) -> Opmaak): List<Blok> {
        val s = Schrijver()
        val rijen = mutableListOf<List<Cel>>()
        var rij = mutableListOf<Cel>()
        val cel = StringBuilder()
        val regel = StringBuilder()
        // Velden: 0x13 opdracht 0x14 resultaat 0x15. Alleen het resultaat tonen, en een inhoudsopgave helemaal niet.
        val opdrachten = ArrayDeque<StringBuilder>()
        val zichtbaar = ArrayDeque<Boolean>()

        fun sluitTabel() {
            if (rij.isNotEmpty()) rijen += rij
            s.tabel(rijen.toList())
            rijen.clear()
            rij = mutableListOf()
        }
        fun naarCel() {
            if (regel.isNotBlank()) { if (cel.isNotEmpty()) cel.append('\n'); cel.append(regel.trim()) }
            regel.clear()
        }
        fun alinea(o: Opmaak) {
            sluitTabel()
            if (regel.isNotBlank()) {
                val lijst = o.lijst && o.kop == 0
                s.tekst((if (lijst) "• " else "") + regel.trim())
                s.alinea(o.kop.coerceAtMost(6), if (lijst) 1 else 0)
            }
            regel.clear()
        }

        for ((cp, c) in tekst.withIndex()) {
            when (c.code) {
                0x13 -> { opdrachten += StringBuilder(); zichtbaar += false; continue }
                0x14 -> { if (zichtbaar.isNotEmpty()) zichtbaar[zichtbaar.lastIndex] = !opdrachten.last().trim().startsWith("TOC"); continue }
                0x15 -> { opdrachten.removeLastOrNull(); zichtbaar.removeLastOrNull(); continue }
            }
            if (zichtbaar.any { !it }) { if (opdrachten.last().length < 20) opdrachten.last().append(c); continue }
            when (c.code) {
                0x07 -> if (opmaak(cp).rijEinde) { rijen += rij; rij = mutableListOf(); regel.clear() } else {
                    naarCel()
                    rij += Cel(listOf(Loop(cel.toString())))
                    cel.clear()
                }
                0x0D -> opmaak(cp).let { if (it.inTabel) naarCel() else alinea(it) }
                0x0C -> { alinea(Opmaak()); s.nieuwePagina() }
                0x0B -> regel.append('\n')
                0x09 -> regel.append(' ')
                0x1E -> regel.append('-')
                in 0..0x1F -> Unit // plek van een afbeelding of noot, zacht afbreekstreepje
                else -> regel.append(c)
            }
        }
        alinea(Opmaak())
        return s.blokken
    }

    /** De tekst kan in stukken door het bestand verspreid staan. */
    private fun stukken(tabel: ByteBuffer, van: Int, lengte: Int): List<Stukje> {
        var i = van
        while (i < van + lengte && tabel.get(i).toInt() == 1) i += 3 + (tabel.getShort(i + 1).toInt() and 0xFFFF)
        if (tabel.get(i).toInt() != 2) throw IOException("beschadigd")
        val n = (tabel.getInt(i + 1) - 4) / 12
        val posities = i + 5
        return List(n) { k ->
            val vanaf = tabel.getInt(posities + 4 * k)
            val plek = tabel.getInt(posities + 4 * (n + 1) + 8 * k + 2)
            val smal = plek and 0x40000000 != 0 // één byte per teken
            Stukje(vanaf, tabel.getInt(posities + 4 * (k + 1)) - vanaf, (plek and 0x3FFFFFFF).let { if (smal) it / 2 else it }, smal)
        }
    }

    /** Alinea-opmaak staat in bladen van 512 bytes; de tabelstroom zegt waar. */
    private fun alineas(doc: ByteBuffer, tabel: ByteBuffer): List<Alinea> {
        val van = doc.getInt(0x0102)
        val bladen = (doc.getInt(0x0106) - 4) / 8
        return (0 until bladen).flatMap { k ->
            val blad = (tabel.getInt(van + 4 * (bladen + 1) + 4 * k) and 0x3FFFFF) * 512
            val aantal = doc.get(blad + 511).toInt() and 0xFF
            (0 until aantal).map { r ->
                val o = (doc.get(blad + 4 * (aantal + 1) + 13 * r).toInt() and 0xFF) * 2
                val opmaak = if (o == 0) Opmaak() else {
                    val cb = doc.get(blad + o).toInt() and 0xFF
                    if (cb == 0) opmaak(doc, blad + o + 2, 2 * (doc.get(blad + o + 1).toInt() and 0xFF)) else opmaak(doc, blad + o + 1, 2 * cb - 1)
                }
                Alinea(doc.getInt(blad + 4 * r), doc.getInt(blad + 4 * (r + 1)), opmaak)
            }
        }.sortedBy { it.van }
    }

    private fun opmaak(doc: ByteBuffer, begin: Int, lengte: Int): Opmaak {
        val stijl = doc.getShort(begin).toInt() and 0xFFFF
        var kop = if (stijl in 1..9) stijl else 0 // stijl 1–9 is in elk Word-bestand "Kop 1" t/m "Kop 9"
        var inTabel = false
        var rijEinde = false
        var lijst = false
        var i = begin + 2
        while (i + 2 < begin + lengte) {
            val code = doc.getShort(i).toInt() and 0xFFFF
            i += 2
            when (code) {
                0x2416 -> inTabel = doc.get(i).toInt() != 0
                0x2417 -> rijEinde = doc.get(i).toInt() != 0
                0x460B -> lijst = doc.getShort(i).toInt() != 0
                0x2640 -> kop = doc.get(i).toInt().let { if (it in 0..8) it + 1 else 0 }
            }
            i += when (code shr 13) { // lengte van de waarde
                0, 1 -> 1
                2, 4, 5 -> 2
                3 -> 4
                7 -> 3
                else -> if (code == 0xD608) 1 + (doc.getShort(i).toInt() and 0xFFFF) else 1 + (doc.get(i).toInt() and 0xFF)
            }
        }
        return Opmaak(kop, inTabel, rijEinde, lijst)
    }

    /** De mini-schijf: blokken ("sectoren") die als een ketting aan elkaar hangen. */
    private class Ole(bytes: ByteArray) {
        private val b = bytes.alsBuffer()
        private val sector = 1 shl b.getShort(0x1E).toInt()
        private val ketting: IntArray
        private val miniKetting: IntArray
        private val mini: ByteArray
        private val stromen = mutableMapOf<String, Pair<Int, Int>>()

        init {
            if (sector != 512 && sector != 4096) throw IOException("beschadigd")
            val kettingSectoren = (0 until 109).map { b.getInt(0x4C + 4 * it) }.toMutableList()
            var extra = b.getInt(0x44)
            var tel = 0
            while (extra >= 0 && tel++ <= bytes.size / sector) {
                val p = plek(extra)
                (0 until sector / 4 - 1).mapTo(kettingSectoren) { b.getInt(p + 4 * it) }
                extra = b.getInt(p + sector - 4)
            }
            ketting = kettingSectoren.filter { it >= 0 }.flatMap { f -> plek(f).let { p -> (0 until sector / 4).map { b.getInt(p + 4 * it) } } }.toIntArray()
            val map = volg(b.getInt(0x30), Int.MAX_VALUE).alsBuffer()
            var wortel = -1 to 0
            for (o in 0..map.limit() - 128 step 128) {
                val naam = String(map.array(), o, (map.getShort(o + 0x40) - 2).coerceIn(0, 62), Charsets.UTF_16LE)
                val plaats = map.getInt(o + 0x74) to map.getInt(o + 0x78)
                when (map.get(o + 0x42).toInt()) {
                    5 -> wortel = plaats
                    2 -> stromen.putIfAbsent(naam, plaats)
                }
            }
            val m = volg(b.getInt(0x3C), Int.MAX_VALUE).alsBuffer()
            miniKetting = IntArray(m.limit() / 4) { m.getInt(it * 4) }
            mini = volg(wortel.first, wortel.second)
        }

        private fun ByteArray.alsBuffer(): ByteBuffer = ByteBuffer.wrap(this).order(ByteOrder.LITTLE_ENDIAN)

        private fun plek(nr: Int): Int {
            val p = (nr + 1L) * sector
            if (p >= b.limit()) throw IOException("beschadigd")
            return p.toInt()
        }

        private fun volg(start: Int, lengte: Int): ByteArray {
            val uit = ByteArrayOutputStream()
            var nr = start
            var tel = 0
            while (nr >= 0 && uit.size() < lengte) {
                if (tel++ > ketting.size) throw IOException("beschadigd") // de ketting loopt in een kring
                val p = plek(nr)
                uit.write(b.array(), p, minOf(sector, b.limit() - p, lengte - uit.size()))
                nr = ketting.getOrElse(nr) { -1 }
            }
            return uit.toByteArray()
        }

        fun stroom(naam: String): ByteBuffer? {
            val (start, lengte) = stromen[naam] ?: return null
            if (lengte >= 4096) return volg(start, lengte).alsBuffer()
            val uit = ByteArrayOutputStream() // kleine stromen staan samen in één grote, in blokjes van 64 bytes
            var nr = start
            while (nr >= 0 && uit.size() < lengte) {
                uit.write(mini, nr * 64, minOf(64, lengte - uit.size()))
                nr = miniKetting.getOrElse(nr) { -1 }
            }
            return uit.toByteArray().alsBuffer()
        }
    }
}
