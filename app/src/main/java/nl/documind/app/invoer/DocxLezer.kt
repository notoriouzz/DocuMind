package nl.documind.app.invoer

import org.w3c.dom.Element
import java.io.IOException
import java.util.zip.ZipFile

/** Word vanaf 2007: een zip met XML. (Met een wachtwoord is het geen zip meer, zie [OudeWordLezer].) */
internal class DocxLezer(private val zip: ZipFile) {
    private class Stijl(val naam: String, val basis: String?, val kop: Int?, val vet: Boolean?, val lijst: Element?)
    private class Niveau(val vorm: String, val tekst: String, val start: Int)

    private val hoofd: String = zip.onderdeel("_rels/.rels")
        ?.let { r -> xml(r).alle("Relationship").firstOrNull { it.attr("Type")?.endsWith("/officeDocument") == true }?.attr("Target") }
        ?.removePrefix("/") ?: "word/document.xml"
    private val verwijzingen: Map<String, String> = deel("_rels/${hoofd.substringAfterLast('/')}.rels")?.alle("Relationship").orEmpty()
        .filter { it.attr("TargetMode") != "External" }
        .associate { it.attr("Id").orEmpty() to it.attr("Target").orEmpty() }
    private val stijlen: Map<String, Stijl> = deel("styles.xml")?.kinderen.orEmpty().filter { it.naam == "style" }
        .associate { it.attr("styleId").orEmpty() to leesStijl(it) }

    // Automatische nummers: numId → abstractNumId → niveaus
    private val lijsten = mutableMapOf<String, String>()
    private val niveaus = mutableMapOf<String, Map<Int, Niveau>>()
    private val beginOpnieuw = mutableMapOf<String, Map<Int, Int>>()
    private val tellers = mutableMapOf<String, IntArray>()

    private val voetnoten = leesNoten("footnotes.xml", "footnote")
    private val eindnoten = leesNoten("endnotes.xml", "endnote")
    private val noten = mutableListOf<Element>()

    private var s = Schrijver()
    private var kop = 0
    private var inspringen = 0
    /** Afbeeldingen en tekstvakken komen ná de alinea waar ze aan vastzitten. */
    private val naAlinea = mutableListOf<() -> Unit>()

    private fun deel(naam: String): Element? = zip.onderdeel(EpubLezer.pad(hoofd, naam))?.let { xml(it) }

    private fun leesStijl(e: Element): Stijl {
        val naam = e.kind("name")?.attr("val").orEmpty().lowercase()
        val kop = KOPSTIJL.matchEntire(naam)?.groupValues?.get(1)?.toInt()
            ?: e.kind("pPr")?.kind("outlineLvl")?.attr("val")?.toIntOrNull()?.let { if (it < 9) it + 1 else 0 }
        return Stijl(naam, e.kind("basedOn")?.attr("val"), kop, aan(e.kind("rPr"), "b"), e.kind("pPr")?.kind("numPr"))
    }

    private fun leesNoten(bestand: String, soort: String): Map<String, Element> =
        deel(bestand)?.kinderen.orEmpty().filter { it.naam == soort && it.attr("type") == null }.associateBy { it.attr("id").orEmpty() }

    private fun leesNummering() {
        for (e in deel("numbering.xml")?.kinderen.orEmpty()) when (e.naam) {
            "abstractNum" -> niveaus[e.attr("abstractNumId").orEmpty()] = e.kinderen.filter { it.naam == "lvl" }.associate { l ->
                (l.attr("ilvl")?.toIntOrNull() ?: 0) to Niveau(
                    l.kind("numFmt")?.attr("val") ?: "decimal", l.kind("lvlText")?.attr("val").orEmpty(), l.kind("start")?.attr("val")?.toIntOrNull() ?: 1,
                )
            }
            "num" -> {
                val id = e.attr("numId").orEmpty()
                lijsten[id] = e.kind("abstractNumId")?.attr("val").orEmpty()
                beginOpnieuw[id] = e.kinderen.filter { it.naam == "lvlOverride" }.mapNotNull { o ->
                    o.kind("startOverride")?.attr("val")?.toIntOrNull()?.let { (o.attr("ilvl")?.toIntOrNull() ?: 0) to it }
                }.toMap()
            }
        }
    }

    fun lees(): List<Blok> {
        val document = xml(zip.onderdeel(hoofd) ?: throw IOException("geen Word-document"))
        leesNummering()
        blokken(document.kind("body") ?: throw IOException("geen inhoud"))
        var i = 0
        while (i < noten.size) { // een noot kan zelf ook weer een noot bevatten
            val noot = noten[i++]
            s.tekst("[$i] ")
            noot.kinderen.filter { it.naam == "p" }.forEach { inhoud(it, vet = false, cursief = false); s.tekst(" ") }
            s.alinea()
        }
        return s.blokken
    }

    private fun blokken(ouder: Element) {
        for (e in ouder.kinderen) when (e.naam) {
            "p" -> alinea(e)
            "tbl" -> s.tabel(rijen(e))
            "sdt" -> {
                // De app maakt zelf een inhoudsopgave; de paginanummers van Word kloppen hier niet meer
                val soort = e.kind("sdtPr")?.alle("docPartGallery")?.firstOrNull()?.attr("val")
                if (soort != "Table of Contents") e.kind("sdtContent")?.let { blokken(it) }
            }
            in WEG -> Unit
            else -> blokken(e)
        }
    }

    private fun rijen(tabel: Element): List<List<Cel>> {
        fun zoek(ouder: Element, naam: String): List<Element> = ouder.kinderen.toList().flatMap {
            when (it.naam) { naam -> listOf(it); in OMHULSELS -> zoek(it, naam); else -> emptyList() }
        }
        return zoek(tabel, "tr").map { tr ->
            zoek(tr, "tc").map { tc ->
                val buiten = s
                s = Schrijver()
                blokken(tc)
                val inhoud = Schrijver.plat(s.blokken)
                s = buiten
                Cel(inhoud, tc.kind("tcPr")?.kind("gridSpan")?.attr("val")?.toIntOrNull()?.coerceIn(1, 60) ?: 1)
            }
        }
    }

    private fun <T> vanStijl(id: String?, wat: (Stijl) -> T?): T? {
        var nu = id
        repeat(12) { // hoogstens 12 diep: een kapotte stijl kan naar zichzelf verwijzen
            val stijl = stijlen[nu ?: return null] ?: return null
            wat(stijl)?.let { return it }
            nu = stijl.basis
        }
        return null
    }

    private fun alinea(p: Element) {
        val pPr = p.kind("pPr")
        val stijl = pPr?.kind("pStyle")?.attr("val")
        val stijlNaam = stijlen[stijl]?.naam.orEmpty()
        if (INHOUDSOPGAVE.containsMatchIn(stijlNaam)) return
        if (aan(pPr, "pageBreakBefore") == true) s.nieuwePagina()
        val eigen = pPr?.kind("outlineLvl")?.attr("val")?.toIntOrNull()
        kop = when {
            stijlNaam == "title" -> Blok.TITEL
            eigen != null -> if (eigen < 9) eigen + 1 else 0
            else -> vanStijl(stijl) { it.kop } ?: 0
        }.coerceAtMost(6)

        val lijst = pPr?.kind("numPr")
        val id = (lijst?.kind("numId") ?: vanStijl(stijl) { it.lijst?.kind("numId") })?.attr("val")
        val diepte = ((lijst?.kind("ilvl") ?: vanStijl(stijl) { it.lijst?.kind("ilvl") })?.attr("val")?.toIntOrNull() ?: 0).coerceIn(0, 8)
        val teken = if (id == null || id == "0" || p.alle("t").all { it.textContent.isBlank() }) "" else nummer(id, diepte)
        if (teken.isNotEmpty()) s.tekst("$teken ")
        inspringen = if (teken.isNotEmpty() && kop == 0) diepte + 1 else 0
        inhoud(p, vet = kop == 0 && vanStijl(stijl) { it.vet } == true, cursief = false)
        s.alinea(kop, inspringen)
        val los = naAlinea.toList()
        naAlinea.clear()
        los.forEach { it() }
    }

    private fun inhoud(ouder: Element, vet: Boolean, cursief: Boolean) {
        for (e in ouder.kinderen) when (e.naam) {
            "t" -> s.tekst(e.textContent, vet, cursief)
            "tab", "ptab" -> s.tekst(" ")
            "cr" -> s.tekst("\n")
            "noBreakHyphen" -> s.tekst("-")
            "sym" -> s.tekst("•")
            "br" -> if (e.attr("type") == "page") { s.alinea(kop, inspringen); s.nieuwePagina() } else s.tekst("\n")
            "footnoteReference", "endnoteReference" -> (if (e.naam[0] == 'f') voetnoten else eindnoten)[e.attr("id")]?.let {
                noten += it
                s.tekst("[${noten.size}]")
            }
            "drawing", "pict", "object" -> beeld(e)
            "r" -> {
                val rPr = e.kind("rPr")
                if (aan(rPr, "vanish") != true) inhoud(e, aan(rPr, "b") ?: vet, aan(rPr, "i") ?: cursief)
            }
            in WEG -> Unit
            else -> inhoud(e, vet, cursief)
        }
    }

    private fun beeld(e: Element) {
        (e.alle("blip").mapNotNull { it.attr("embed") } + e.alle("imagedata").mapNotNull { it.attr("id") }).distinct()
            .mapNotNull { verwijzingen[it] }
            .mapNotNull { doel -> zip.onderdeel(if (doel.startsWith("/")) doel.drop(1) else EpubLezer.pad(hoofd, doel)) }
            .forEach { naAlinea += { s.blokken += Blok.Afbeelding(it) } }
        // Alleen de buitenste tekstvakken: een tekstvak daarin komt vanzelf mee
        e.alle("txbxContent")
            .filter { t -> generateSequence(t.parentNode) { it.parentNode }.takeWhile { it !== e }.none { it.naam == "Fallback" || it.naam == "txbxContent" } }
            .forEach { naAlinea += { blokken(it) } }
    }

    private fun nummer(numId: String, diepte: Int): String {
        val abstract = lijsten[numId] ?: return ""
        val alle = niveaus[abstract] ?: return "•"
        val niveau = alle[diepte] ?: return ""
        fun start(d: Int) = alle[d]?.start ?: 1
        val stand = tellers.getOrPut(abstract) { IntArray(9) { start(it) - 1 } }
        beginOpnieuw.remove(numId)?.forEach { (d, begin) -> if (d in 0..8) stand[d] = begin - 1 }
        stand[diepte]++
        for (d in diepte + 1..8) stand[d] = start(d) - 1
        return when (niveau.vorm) {
            "bullet" -> "•"
            "none" -> ""
            else -> PLEK.replace(niveau.tekst) { m ->
                val d = m.groupValues[1].toInt() - 1
                telvorm(stand[d].coerceAtLeast(start(d)), alle[d]?.vorm ?: "decimal")
            }.trim()
        }
    }

    private companion object {
        val OMHULSELS = setOf("sdt", "sdtContent", "customXml", "ins", "moveTo")
        /** Opmaak, verwijderde tekst en dubbele versies van plaatjes voor oude Word-versies. */
        val WEG = setOf("pPr", "rPr", "tcPr", "sectPr", "del", "moveFrom", "instrText", "delText", "Fallback")
        val KOPSTIJL = Regex("""heading ([1-9])""")
        val INHOUDSOPGAVE = Regex("""^(?:toc|contents|inhopg) (?:\d|heading)""")
        val PLEK = Regex("""%([1-9])""")

        /** Staat deze opmaak aan (true), uit (false), of wordt er niets over gezegd (null)? */
        fun aan(pr: Element?, naam: String): Boolean? = pr?.kind(naam)?.let { it.attr("val") !in setOf("0", "false", "off", "none") }
    }
}

private fun Sequence<Element>?.orEmpty(): Sequence<Element> = this ?: emptySequence()

/** Nummer in de vorm die Word of OpenDocument opgeeft: 3, c, C, iii of III. */
internal fun telvorm(n: Int, vorm: String): String = when (vorm) {
    "lowerLetter", "a" -> letters(n)
    "upperLetter", "A" -> letters(n).uppercase()
    "lowerRoman", "i" -> romeins(n).lowercase()
    "upperRoman", "I" -> romeins(n)
    else -> "$n"
}

private fun letters(n: Int): String = if (n < 1) "" else ('a' + (n - 1) % 26).toString().repeat((n - 1) / 26 + 1)

private val ROMEINS = listOf(1000 to "M", 900 to "CM", 500 to "D", 400 to "CD", 100 to "C", 90 to "XC", 50 to "L", 40 to "XL", 10 to "X", 9 to "IX", 5 to "V", 4 to "IV", 1 to "I")

private fun romeins(n: Int): String = buildString {
    var rest = n.coerceIn(0, 3999)
    for ((waarde, teken) in ROMEINS) while (rest >= waarde) { append(teken); rest -= waarde }
}
