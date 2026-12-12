package nl.documind.app.invoer

import java.io.ByteArrayOutputStream
import java.nio.charset.Charset

/** RTF: tekst met opdrachten als `\b` en `\par`, in groepen tussen accolades. */
internal class RtfLezer(private val b: ByteArray) {
    private enum class Doel { TEKST, STIJLEN, BEELD, NOOT }
    private data class Stand(
        val vet: Boolean = false, val cursief: Boolean = false, val verborgen: Boolean = false, val overslaan: Boolean = false,
        /** Zoveel vervangende tekens volgen er na een `\u`-teken. */
        val vervangers: Int = 1,
        val doel: Doel = Doel.TEKST,
    )
    private class Stijl { val naam = StringBuilder(); var kop = 0; var nr = 0 }

    private var s = Schrijver()
    private var tekenset: Charset = Bestandslezer.WINDOWS
    private var stand = Stand()
    private val stapel = ArrayDeque<Stand>()
    private val bytes = ByteArrayOutputStream()
    private var negeer = 0

    private val stijlen = mutableMapOf<Int, Stijl>()
    private var stijl = Stijl()
    private var kop = 0
    private var alineaStijl = 0
    private var lijst = false

    private var inTabel = false
    private var celVan = 0
    private var rij = mutableListOf<Cel>()
    private val rijen = mutableListOf<List<Cel>>()

    private var beeld = StringBuilder()
    private var beeldBruikbaar = false
    private val noten = mutableListOf<List<Loop>>()
    /** Gevuld zolang we in een voetnoot zitten: de schrijver van de gewone tekst. */
    private var hoofdtekst: Schrijver? = null

    fun lees(): List<Blok> {
        var i = 0
        while (i < b.size) when (val c = teken(i)) {
            '{' -> { spoel(); stapel += stand; i++ }
            '}' -> { spoel(); sluitGroep(); i++ }
            '\\' -> i = opdracht(i + 1)
            '\r', '\n' -> i++
            else -> { gewoon(c.code); i++ }
        }
        spoel()
        alinea()
        sluitTabel()
        noten.forEachIndexed { n, t -> s.tekst("[${n + 1}] "); s.tekst(t); s.alinea() }
        return s.blokken
    }

    private fun teken(i: Int): Char = if (i in b.indices) (b[i].toInt() and 0xFF).toChar() else ' '

    private fun gewoon(code: Int) {
        if (negeer > 0) negeer-- else bytes.write(code)
    }

    /** Sommige tekens bestaan uit twee bytes (Japans bijvoorbeeld): eerst verzamelen, dan pas omzetten. */
    private fun spoel() {
        if (bytes.size() == 0) return
        val t = String(bytes.toByteArray(), tekenset)
        bytes.reset()
        tekst(t)
    }

    private fun tekst(t: String) {
        if (stand.overslaan) return
        when (stand.doel) {
            Doel.STIJLEN -> stijl.naam.append(t)
            Doel.BEELD -> beeld.append(t)
            else -> if (!stand.verborgen) s.tekst(t, stand.vet, stand.cursief)
        }
    }

    private fun sluitGroep() {
        val oud = stand
        stand = stapel.removeLastOrNull() ?: return
        if (oud.overslaan) return
        when (oud.doel) {
            Doel.STIJLEN -> { if (stijl.naam.isNotBlank()) stijlen[stijl.nr] = stijl; stijl = Stijl() }
            Doel.BEELD -> if (stand.doel != Doel.BEELD) sluitBeeld()
            Doel.NOOT -> if (stand.doel != Doel.NOOT) hoofdtekst?.let { h ->
                s.alinea()
                noten += Schrijver.plat(s.blokken)
                s = h
                hoofdtekst = null
                s.tekst("[${noten.size}]")
            }
            Doel.TEKST -> Unit
        }
    }

    private fun sluitBeeld() {
        val hex = beeld.filter { Character.digit(it, 16) >= 0 }
        beeld = StringBuilder()
        if (beeldBruikbaar && !inTabel && hoofdtekst == null) {
            alinea()
            s.blokken += Blok.Afbeelding(ByteArray(hex.length / 2) { ((Character.digit(hex[it * 2], 16) shl 4) + Character.digit(hex[it * 2 + 1], 16)).toByte() })
            celVan = s.blokken.size
        }
        beeldBruikbaar = false
    }

    /** Verwerkt de opdracht die op [start] begint (ná de backslash) en geeft de plaats erachter. */
    private fun opdracht(start: Int): Int {
        val c = teken(start)
        if (c == '\'') { // \'e9 = één byte
            "${teken(start + 1)}${teken(start + 2)}".toIntOrNull(16)?.let { gewoon(it) }
            return start + 3
        }
        spoel()
        if (c !in 'a'..'z' && c !in 'A'..'Z') {
            when (c) {
                '\\', '{', '}' -> gewoon(c.code)
                '~' -> tekst(" ")
                '_' -> tekst("-")
                '*' -> if (!begintMet(start + 1, "\\shppict") && !begintMet(start + 1, "\\footnote")) stand = stand.copy(overslaan = true)
                '\r', '\n' -> alinea()
            }
            return start + 1
        }
        var i = start
        while (teken(i) in 'a'..'z' || teken(i) in 'A'..'Z') i++
        val woord = String(b, start, i - start, Charsets.ISO_8859_1)
        val getalVan = i
        if (teken(i) == '-') i++
        while (i < b.size && teken(i) in '0'..'9') i++
        val getal = String(b, getalVan, i - getalVan, Charsets.ISO_8859_1).toIntOrNull()
        if (i < b.size && teken(i) == ' ') i++
        if (woord == "bin") return (i.toLong() + (getal ?: 0).coerceAtLeast(0)).coerceAtMost(b.size.toLong()).toInt()
        voerUit(woord, getal)
        return i
    }

    private fun begintMet(i: Int, t: String) = t.indices.all { teken(i + it) == t[it] }

    private fun voerUit(woord: String, n: Int?) {
        when (woord) {
            "ansicpg" -> runCatching { Charset.forName("windows-$n") }.onSuccess { tekenset = it }
            "uc" -> stand = stand.copy(vervangers = (n ?: 1).coerceIn(0, 8))
            "u" -> {
                if (n != null) tekst((if (n < 0) n + 65536 else n).toChar().toString())
                negeer = stand.vervangers
            }
            in GEEN_TEKST -> stand = stand.copy(overslaan = true)
        }
        if (stand.overslaan) return
        if (stand.doel == Doel.STIJLEN) {
            if (woord == "s") stijl.nr = n ?: 0 else if (woord == "outlinelevel" && n in 0..8) stijl.kop = n!! + 1
            return
        }
        when (woord) {
            "stylesheet" -> stand = stand.copy(doel = Doel.STIJLEN)
            "pict" -> stand = stand.copy(doel = Doel.BEELD)
            "pngblip", "jpegblip" -> beeldBruikbaar = true
            "footnote" -> if (hoofdtekst == null) { stand = stand.copy(doel = Doel.NOOT); hoofdtekst = s; s = Schrijver() }
            "b" -> stand = stand.copy(vet = n != 0)
            "i" -> stand = stand.copy(cursief = n != 0)
            "v", "deleted" -> stand = stand.copy(verborgen = n != 0)
            "plain" -> stand = stand.copy(vet = false, cursief = false, verborgen = false)
            "pard" -> if (stand.doel == Doel.TEKST && !lijst) { kop = 0; alineaStijl = 0; inTabel = false }
            "s" -> if (hoofdtekst == null) alineaStijl = n ?: 0
            "outlinelevel" -> if (n in 0..8) kop = n!! + 1
            "listtext", "pntext" -> lijst = true // in deze groep staat het nummer al als tekst
            "intbl" -> inTabel = true
            "line" -> tekst("\n")
            "par", "sect" -> alinea()
            "page" -> if (!inTabel) { alinea(); paginagrens() }
            "pagebb" -> if (!inTabel) paginagrens()
            "cell" -> { inTabel = true; alinea(); sluitCel() }
            "row" -> { if (rij.isNotEmpty()) rijen += rij; rij = mutableListOf(); celVan = s.blokken.size }
            else -> LETTERLIJK[woord]?.let { tekst(it) }
        }
    }

    private fun paginagrens() {
        if (rij.isEmpty() && rijen.isEmpty()) s.nieuwePagina()
        celVan = s.blokken.size
    }

    private fun sluitCel() {
        val inhoud = s.blokken.subList(celVan.coerceAtMost(s.blokken.size), s.blokken.size)
        rij += Cel(Schrijver.plat(inhoud))
        inhoud.clear()
    }

    private fun alinea() {
        if (hoofdtekst != null) return s.alinea()
        if (!inTabel && (rijen.isNotEmpty() || rij.isNotEmpty())) { // eerste alinea ná een tabel
            val t = s.neem()
            if (t.all { it.tekst.isBlank() }) return
            sluitTabel()
            s.tekst(t)
        }
        val eigen = stijlen[alineaStijl]
        val naam = eigen?.naam?.toString()?.trim()?.trimEnd(';')?.lowercase().orEmpty()
        val niveau = if (inTabel) 0 else (kop.takeIf { it > 0 } ?: eigen?.kop?.takeIf { it > 0 } ?: KOPSTIJL.matchEntire(naam)?.groupValues?.get(1)?.toInt() ?: 0).coerceAtMost(6)
        if (lijst) s.neem().let { t -> s.tekst(t.mapIndexed { i, l -> if (i == 0) l.copy(tekst = l.tekst.trimStart()) else l }) }
        if (INHOUDSOPGAVE.containsMatchIn(naam)) s.neem()
        else s.alinea(if (naam == "title") Blok.TITEL else niveau, if (lijst && niveau == 0) 1 else 0)
        lijst = false
        if (!inTabel) celVan = s.blokken.size
    }

    private fun sluitTabel() {
        if (rij.isNotEmpty()) rijen += rij
        s.tabel(rijen.toList())
        rijen.clear()
        rij = mutableListOf()
        celVan = s.blokken.size
    }

    private companion object {
        val GEEN_TEKST = setOf(
            "fonttbl", "colortbl", "info", "header", "headerl", "headerr", "headerf", "footer", "footerl", "footerr", "footerf", "fldinst", "nonshppict",
            "object", "bkmkstart", "bkmkend", "listtable", "listoverridetable", "rsidtbl", "generator", "themedata", "datastore", "xmlnstbl",
        )
        val LETTERLIJK = mapOf(
            "tab" to " ", "emdash" to "—", "endash" to "–", "bullet" to "•", "lquote" to "‘", "rquote" to "’", "ldblquote" to "“", "rdblquote" to "”",
            "emspace" to " ", "enspace" to " ", "qmspace" to " ",
        )
        val KOPSTIJL = Regex("""heading ([1-9])""")
        val INHOUDSOPGAVE = Regex("""^(?:toc|contents|inhopg) (?:\d|heading)""")
    }
}
