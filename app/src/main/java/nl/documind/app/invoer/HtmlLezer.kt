package nl.documind.app.invoer

import org.w3c.dom.Element
import java.io.IOException
import java.net.URLDecoder
import java.util.Base64
import java.util.zip.ZipFile

/** Leest HTML, ook als die rommelig is: tekst, koppen, lijsten, tabellen en meegeleverde afbeeldingen. */
internal class HtmlLezer(private val afbeelding: (String) -> ByteArray?) {
    private class Lijst(val genummerd: Boolean, var nummer: Int)

    private val s = Schrijver()
    private var vet = 0
    private var cursief = 0
    private var kop = 0
    private var letterlijk = 0
    private val lijsten = ArrayDeque<Lijst>()

    // Alleen de buitenste tabel wordt een tabel; een tabel in een cel wordt gewone tekst
    private var diepte = 0
    private val rijen = mutableListOf<MutableList<Cel>>()
    private var celVan = -1
    private var celBreedte = 1

    fun lees(html: String): List<Blok> {
        var i = 0
        while (i < html.length) {
            val open = html.indexOf('<', i)
            if (open < 0) { tekst(html.substring(i)); break }
            if (open > i) tekst(html.substring(i, open))
            if (html.startsWith("<!--", open)) {
                i = html.indexOf("-->", open).let { if (it < 0) html.length else it + 3 }
                continue
            }
            val volgend = html.getOrElse(open + 1) { ' ' }
            if (!volgend.isLetter() && volgend !in "/!?") { tekst("<"); i = open + 1; continue } // "a < b"
            val m = TAG.matchAt(html, open)
            if (m == null) { // <!doctype>, <?xml?> of kapot
                i = html.indexOf('>', open).let { if (it < 0) html.length else it + 1 }
                continue
            }
            i = m.range.last + 1
            val sluit = m.groupValues[1].isNotEmpty()
            val naam = m.groupValues[2].lowercase().substringAfter(':')
            if (naam in OVERSLAAN && !sluit) {
                if (!m.value.endsWith("/>")) OVERSLAAN.getValue(naam).find(html, i)?.let { i = it.range.last + 1 }
                continue
            }
            tag(naam, sluit, m.groupValues[3])
        }
        alinea()
        if (diepte > 0) sluitTabel()
        return s.blokken
    }

    private fun alinea() = s.alinea(kop, if (kop == 0) lijsten.size else 0)

    /** Grens van een blok. `<li><p>tekst</p></li>`: het opsommingsteken blijft bij de tekst. */
    private fun grens() {
        val t = s.neem()
        s.tekst(t)
        if (!TEKEN.matches(t.joinToString("") { it.tekst })) alinea()
    }

    private fun sluitCel() {
        if (celVan < 0) return
        alinea()
        val inhoud = s.blokken.subList(celVan, s.blokken.size)
        if (rijen.isEmpty()) rijen += mutableListOf<Cel>()
        rijen.last() += Cel(Schrijver.plat(inhoud), celBreedte)
        inhoud.clear()
        celVan = -1
    }

    private fun sluitTabel() {
        sluitCel()
        s.tabel(rijen.toList())
        rijen.clear()
    }

    private fun tekst(ruw: String) {
        val t = ontcijfer(ruw)
        if (letterlijk > 0) return s.tekst(t, vet > 0, cursief > 0)
        val plat = t.replace(WIT, " ")
        s.tekst(if (s.eindigtOpWit) plat.trimStart(' ') else plat, vet > 0, cursief > 0)
    }

    private fun tag(naam: String, sluit: Boolean, rest: String) {
        fun tel(nu: Int) = (nu + if (sluit) -1 else 1).coerceAtLeast(0)
        when (naam) {
            "b", "strong" -> vet = tel(vet)
            "i", "em", "cite" -> cursief = tel(cursief)
            "br" -> s.tekst("\n")
            "h1", "h2", "h3", "h4", "h5", "h6" -> { alinea(); kop = if (sluit || celVan >= 0) 0 else naam[1] - '0' }
            "pre" -> { alinea(); letterlijk = tel(letterlijk) }
            "ul", "ol" -> {
                alinea()
                if (sluit) lijsten.removeLastOrNull() else lijsten += Lijst(naam == "ol", attribuut(rest, "start")?.toIntOrNull() ?: 1)
            }
            "li" -> {
                alinea()
                if (!sluit) s.tekst(lijsten.lastOrNull()?.takeIf { it.genummerd }?.let { "${it.nummer++}. " } ?: "• ")
            }
            "table" -> {
                alinea()
                diepte = tel(diepte)
                if (sluit && diepte == 0) sluitTabel()
            }
            "tr" -> if (diepte == 1) { sluitCel(); if (!sluit) rijen += mutableListOf<Cel>() } else alinea()
            "td", "th" -> if (diepte == 1) {
                sluitCel()
                if (!sluit) {
                    alinea()
                    celVan = s.blokken.size
                    celBreedte = attribuut(rest, "colspan")?.toIntOrNull()?.coerceIn(1, 20) ?: 1
                }
            } else alinea()
            "img", "image" -> if (celVan < 0) {
                (attribuut(rest, "src") ?: attribuut(rest, "href"))?.let { runCatching { afbeelding(it) }.getOrNull() }
                    ?.let { alinea(); s.blokken += Blok.Afbeelding(it) }
            }
            in BLOKKEN -> grens()
        }
    }

    companion object {
        fun lees(html: String): List<Blok> = HtmlLezer { src ->
            if (src.startsWith("data:image/") && ";base64," in src) Base64.getMimeDecoder().decode(src.substringAfter(";base64,")) else null
        }.lees(html)

        private val TAG = Regex("""<(/?)([A-Za-z][\w:-]*)((?:[^>"']|"[^"]*"|'[^']*')*)>""")
        private val WIT = Regex("""[ \t\r\n]+""")
        private val TEKEN = Regex("""\s*(?:•|\d+\.)\s*""")

        /** Deze onderdelen slaan we met inhoud en al over, tot aan hun sluit-tag. */
        private val OVERSLAAN = listOf("script", "style", "head", "template", "noscript", "nav", "select", "textarea", "button", "del")
            .associateWith { Regex("""</\s*(?:\w+:)?$it\s*>""", RegexOption.IGNORE_CASE) }
        private val BLOKKEN = setOf(
            "p", "div", "section", "article", "header", "footer", "main", "aside", "blockquote", "figure", "figcaption", "dl", "dt", "dd",
            "hr", "address", "body", "form", "fieldset", "caption", "details", "summary",
        )

        private fun attribuut(rest: String, naam: String): String? =
            Regex("""(?:^|[\s:])$naam\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s"'>]+))""", RegexOption.IGNORE_CASE).find(rest)
                ?.let { ontcijfer(it.groupValues[1] + it.groupValues[2] + it.groupValues[3]) }

        private val ENTITEIT = Regex("""&(#\d{1,7}|#[xX][0-9a-fA-F]{1,6}|\w{2,8});""")

        private val NAMEN: Map<String, String> =
            ("nbsp iexcl cent pound curren yen brvbar sect uml copy ordf laquo not shy reg macr deg plusmn sup2 sup3 acute micro para middot cedil sup1 ordm raquo " +
                "frac14 frac12 frac34 iquest Agrave Aacute Acirc Atilde Auml Aring AElig Ccedil Egrave Eacute Ecirc Euml Igrave Iacute Icirc Iuml ETH Ntilde Ograve " +
                "Oacute Ocirc Otilde Ouml times Oslash Ugrave Uacute Ucirc Uuml Yacute THORN szlig agrave aacute acirc atilde auml aring aelig ccedil egrave eacute " +
                "ecirc euml igrave iacute icirc iuml eth ntilde ograve oacute ocirc otilde ouml divide oslash ugrave uacute ucirc uuml yacute thorn yuml")
                .split(' ').mapIndexed { i, n -> n to (160 + i).toChar().toString() }.toMap() +
                mapOf(
                    "amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'", "ndash" to "–", "mdash" to "—", "lsquo" to "‘", "rsquo" to "’",
                    "sbquo" to "‚", "ldquo" to "“", "rdquo" to "”", "bdquo" to "„", "bull" to "•", "hellip" to "…", "euro" to "€", "trade" to "™",
                    "larr" to "←", "rarr" to "→", "ensp" to " ", "emsp" to " ", "thinsp" to " ", "zwnj" to "", "zwj" to "", "ne" to "≠", "le" to "≤",
                    "ge" to "≥", "minus" to "−",
                )

        fun ontcijfer(t: String): String = if ('&' !in t) t else ENTITEIT.replace(t) { m ->
            val e = m.groupValues[1]
            val code = when {
                !e.startsWith("#") -> return@replace NAMEN[e] ?: m.value
                e[1] in "xX" -> e.drop(2).toInt(16)
                else -> e.drop(1).toInt()
            }
            if (code in 1..0x10FFFF && code !in 0xD800..0xDFFF) String(Character.toChars(code)) else ""
        }
    }
}

/** E-boek: een zip met per hoofdstuk een HTML-bestand. */
internal object EpubLezer {
    fun lees(zip: ZipFile): List<Blok> {
        val opfPad = xml(zip.onderdeel("META-INF/container.xml")!!).alle("rootfile").firstOrNull()?.attr("full-path") ?: throw IOException("geen inhoud")
        val opf = xml(zip.onderdeel(opfPad) ?: throw IOException("geen inhoud"))
        val items = opf.alle("item").associateBy { it.attr("id") }
        val paden = opf.alle("itemref").filter { it.attr("linear") != "no" }
            .mapNotNull { items[it.attr("idref")] }
            .filter { "nav" !in it.attr("properties").orEmpty().split(' ') } // de app maakt zelf een inhoudsopgave
            .mapNotNull { it.attr("href") }.map { pad(opfPad, it) }
        // Versleutelde lettertypen zijn geen probleem; versleutelde tekst is kopieerbeveiliging
        val versleuteld = zip.onderdeel("META-INF/encryption.xml")?.let { x -> xml(x).alle("CipherReference").mapNotNull { it.attr("URI") } }.orEmpty()
        if (paden.any { it in versleuteld }) throw BeveiligdException()

        val delen = paden.mapNotNull { p -> zip.onderdeel(p)?.let { p to HtmlLezer { src -> zip.onderdeel(pad(p, src)) }.lees(Bestandslezer.naarTekst(it, html = true)) } }
        // Geen enkele echte kop? Dan komen de hoofdstukken uit de inhoudsopgave van het boek
        val namen = if (delen.any { (_, blokken) -> blokken.any { it is Blok.Alinea && it.kop > 0 } }) emptyMap()
        else runCatching { inhoudsopgave(zip, opfPad, items.values) }.getOrDefault(emptyMap())
        val s = Schrijver()
        for ((p, blokken) in delen) {
            s.nieuwePagina()
            val kop = namen[p]
            val eerste = blokken.firstOrNull()
            s.blokken += when {
                kop == null -> blokken
                eerste is Blok.Alinea && eerste.tekst.joinToString("") { it.tekst }.trim().equals(kop.tekst.single().tekst, ignoreCase = true) -> listOf(kop) + blokken.drop(1)
                else -> listOf(kop) + blokken
            }
        }
        return s.blokken
    }

    /** Per HTML-bestand de naam van het hoofdstuk: uit toc.ncx (EPUB 2) of het nav-bestand (EPUB 3). */
    private fun inhoudsopgave(zip: ZipFile, opfPad: String, items: Collection<Element>): Map<String, Blok.Alinea> {
        val ncx = items.firstOrNull { it.attr("media-type") == "application/x-dtbncx+xml" }?.attr("href")
        val bron = pad(opfPad, ncx ?: items.first { "nav" in it.attr("properties").orEmpty().split(' ') }.attr("href")!!)
        val wortel = xml(zip.onderdeel(bron)!!)
        val uit = LinkedHashMap<String, Blok.Alinea>()
        for (e in wortel.alle(if (ncx != null) "navPoint" else "a")) {
            val doel = (if (ncx != null) e.kind("content")?.attr("src") else e.attr("href")) ?: continue
            val naam = (if (ncx != null) e.kind("navLabel") else e)?.textContent.orEmpty().trim().replace(Regex("""\s+"""), " ")
            val diepte = generateSequence(e.parentNode) { it.parentNode }.count { it.naam == if (ncx != null) "navPoint" else "ol" } + if (ncx != null) 1 else 0
            if (naam.isNotEmpty()) uit.putIfAbsent(pad(bron, doel), Blok.Alinea(listOf(Loop(naam)), kop = diepte.coerceIn(1, 6)))
        }
        return uit
    }

    /** "tekst/h1.xhtml" + "../img/a.png" → "img/a.png". */
    fun pad(basis: String, verwijzing: String): String {
        val delen = ArrayDeque(basis.split('/').dropLast(1))
        for (d in URLDecoder.decode(verwijzing.substringBefore('#').replace("+", "%2B"), "UTF-8").split('/')) when (d) {
            "", "." -> Unit
            ".." -> delen.removeLastOrNull()
            else -> delen += d
        }
        return delen.joinToString("/")
    }
}
