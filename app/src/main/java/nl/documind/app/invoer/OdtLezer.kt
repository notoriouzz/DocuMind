package nl.documind.app.invoer

import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.IOException
import java.util.zip.ZipFile

/** OpenDocument-tekst (LibreOffice, Google Documenten). */
internal class OdtLezer(private val zip: ZipFile) {
    private class Stijl(val ouder: String?, val vet: Boolean?, val cursief: Boolean?, val paginaErvoor: Boolean)
    private class Telling(val stijl: String?) { val standen = IntArray(11) }

    private val stijlen = mutableMapOf<String, Stijl>()
    private val lijststijlen = mutableMapOf<String, Map<Int, Element>>()
    private var kopstijl: Map<Int, Element> = emptyMap()
    private val koppen = IntArray(11)
    private val tellingen = mutableMapOf<String, Telling>()
    private var laatste: Telling? = null
    private val noten = mutableListOf<Element>()
    private var s = Schrijver()
    /** Afbeeldingen en tekstvakken komen ná de alinea waar ze aan vastzitten. */
    private val naAlinea = mutableListOf<() -> Unit>()

    fun lees(): List<Blok> {
        if (zip.onderdeel("META-INF/manifest.xml")?.let { "encryption-data" in String(it) } == true) throw BeveiligdException()
        val inhoud = xml(zip.onderdeel("content.xml")!!)
        zip.onderdeel("styles.xml")?.let { leesStijlen(xml(it)) }
        leesStijlen(inhoud)
        blokken(inhoud.kind("body")?.kind("text") ?: throw IOException("geen tekstdocument")) // bijv. een rekenblad
        var i = 0
        while (i < noten.size) {
            val noot = noten[i++]
            s.tekst("[$i] ")
            noot.kinderen.forEach { inhoud(it, vet = false, cursief = false); s.tekst(" ") }
            s.alinea()
        }
        return s.blokken
    }

    private fun leesStijlen(wortel: Element) {
        fun niveaus(e: Element) = e.kinderen.filter { it.attr("level") != null }.associateBy { it.attr("level")!!.toInt() }
        for (groep in wortel.kinderen.filter { it.naam == "styles" || it.naam == "automatic-styles" }) for (e in groep.kinderen) when (e.naam) {
            "style" -> {
                val t = e.kind("text-properties")
                stijlen[e.attr("name").orEmpty()] = Stijl(
                    ouder = e.attr("parent-style-name"),
                    vet = t?.attr("font-weight")?.let { it == "bold" || (it.toIntOrNull() ?: 0) >= 600 },
                    cursief = t?.attr("font-style")?.let { it == "italic" },
                    paginaErvoor = e.kind("paragraph-properties")?.attr("break-before") == "page",
                )
            }
            "list-style" -> lijststijlen[e.attr("name").orEmpty()] = niveaus(e)
            "outline-style" -> kopstijl = niveaus(e)
        }
    }

    private fun blokken(ouder: Element) {
        for (e in ouder.kinderen) when (e.naam) {
            "p" -> alinea(e, 0, "")
            "h" -> niveau(e).let { n -> alinea(e, n, if (e.textContent.isBlank()) "" else nummer(kopstijl, koppen, n)) }
            "list" -> lijst(e, 1, null, null)
            "table" -> s.tabel(rijen(e))
            "table-of-content", "tracked-changes", "annotation", "forms", "sequence-decls" -> Unit
            "frame", "custom-shape" -> { beeld(e); los() }
            else -> blokken(e)
        }
    }

    private fun niveau(e: Element) = (e.attr("outline-level")?.toIntOrNull() ?: 1).coerceIn(1, 6)

    /** Telt één verder en geeft het nummer, bijvoorbeeld "2.1." (leeg = geen nummering, "•" = opsomming). */
    private fun nummer(vormen: Map<Int, Element>, standen: IntArray, diepte: Int, vast: Int? = null): String {
        val vorm = vormen[diepte]
        if (vorm == null || vorm.naam == "list-level-style-bullet" || vorm.naam == "list-level-style-image") return if (vorm == null) "" else "•"
        standen[diepte] = vast ?: if (standen[diepte] == 0) vorm.attr("start-value")?.toIntOrNull() ?: 1 else standen[diepte] + 1
        standen.fill(0, diepte + 1)
        if (vorm.attr("num-format").isNullOrEmpty()) return ""
        val toon = (vorm.attr("display-levels")?.toIntOrNull() ?: 1).coerceIn(1, diepte)
        val cijfers = (diepte - toon + 1..diepte).joinToString(".") { telvorm(standen[it].coerceAtLeast(1), vormen[it]?.attr("num-format") ?: "1") }
        return vorm.attr("num-prefix").orEmpty() + cijfers + vorm.attr("num-suffix").orEmpty()
    }

    private fun lijst(e: Element, diepte: Int, stijlBoven: String?, tellingBoven: Telling?) {
        val stijl = e.attr("style-name") ?: stijlBoven
        val telling = tellingBoven
            ?: e.attr("continue-list")?.let { tellingen[it] }
            ?: laatste?.takeIf { e.attr("continue-numbering") == "true" && it.stijl == stijl }
            ?: Telling(stijl)
        laatste = telling
        e.attr("id")?.let { tellingen[it] = telling }
        for (item in e.kinderen) {
            val eerste = item.kinderen.firstOrNull()
            var teken = ""
            if (item.naam == "list-item" && diepte <= 10 && eerste?.naam != "list" && eerste?.textContent?.isNotBlank() == true) {
                teken = nummer(lijststijlen[stijl].orEmpty(), telling.standen, diepte, item.attr("start-value")?.toIntOrNull())
            }
            for (k in item.kinderen) when (k.naam) {
                "list" -> lijst(k, diepte + 1, stijl, telling)
                "p", "h" -> { alinea(k, if (k.naam == "h") niveau(k) else 0, teken, diepte); teken = "" }
            }
        }
    }

    private fun <T> vanStijl(naam: String?, wat: (Stijl) -> T?): T? {
        var nu = naam
        repeat(12) { // hoogstens 12 diep: een kapotte stijl kan naar zichzelf verwijzen
            val stijl = stijlen[nu ?: return null] ?: return null
            wat(stijl)?.let { return it }
            nu = stijl.ouder
        }
        return null
    }

    private fun alinea(e: Element, kop: Int, teken: String, inspringen: Int = 0) {
        val stijl = e.attr("style-name")
        if (stijlen[stijl]?.paginaErvoor == true) s.nieuwePagina()
        if (teken.isNotEmpty()) s.tekst("$teken ")
        inhoud(e, vet = kop == 0 && vanStijl(stijl) { it.vet } == true, cursief = kop == 0 && vanStijl(stijl) { it.cursief } == true)
        val titel = stijl == "Title" || stijlen[stijl]?.ouder == "Title"
        s.alinea(if (titel) Blok.TITEL else kop, if (kop == 0) inspringen else 0)
        los()
    }

    private fun los() {
        val nu = naAlinea.toList()
        naAlinea.clear()
        nu.forEach { it() }
    }

    private fun inhoud(ouder: Element, vet: Boolean, cursief: Boolean) {
        for (n in generateSequence(ouder.firstChild) { it.nextSibling }) {
            if (n.nodeType == Node.TEXT_NODE) s.tekst(n.nodeValue.replace(WIT, " "), vet, cursief)
            val e = n as? Element ?: continue
            when (e.naam) {
                "s" -> s.tekst(" ".repeat((e.attr("c")?.toIntOrNull() ?: 1).coerceIn(1, 80)), vet, cursief)
                "tab" -> s.tekst(" ")
                "line-break" -> s.tekst("\n")
                "note" -> e.kind("note-body")?.let { noten += it; s.tekst("[${noten.size}]") }
                "frame", "custom-shape" -> beeld(e)
                "annotation" -> Unit
                "span" -> e.attr("style-name").let { st -> inhoud(e, vanStijl(st) { it.vet } ?: vet, vanStijl(st) { it.cursief } ?: cursief) }
                else -> inhoud(e, vet, cursief)
            }
        }
    }

    private fun beeld(e: Element) {
        e.kinderen.filter { it.naam == "image" }.firstNotNullOfOrNull { b -> b.attr("href")?.let { zip.onderdeel(it.removePrefix("./")) } }
            ?.let { naAlinea += { s.blokken += Blok.Afbeelding(it) } }
        e.kind("text-box")?.let { naAlinea += { blokken(it) } }
    }

    private fun rijen(tabel: Element): List<List<Cel>> = tabel.kinderen.toList().flatMap { e ->
        when (e.naam) {
            "table-header-rows", "table-rows", "table-row-group" -> rijen(e)
            "table-row" -> listOf(e.kinderen.filter { it.naam == "table-cell" }.map { c ->
                val buiten = s
                s = Schrijver()
                blokken(c)
                val inhoud = Schrijver.plat(s.blokken)
                s = buiten
                Cel(inhoud, c.attr("number-columns-spanned")?.toIntOrNull()?.coerceIn(1, 60) ?: 1)
            }.toList())
            else -> emptyList()
        }
    }

    private companion object {
        val WIT = Regex("""[ \t\r\n]+""")
    }
}
