package nl.documind.app.invoer

/** Gewone tekst en Markdown. */
internal object TekstLezer {

    fun tekst(inhoud: String): List<Blok> {
        val s = Schrijver()
        inhoud.split('\u000C').forEachIndexed { i, pagina ->
            if (i > 0) s.nieuwePagina()
            for (regel in pagina.lines()) {
                if (regel.isBlank()) s.alinea()
                else {
                    if (!s.leeg) s.tekst("\n")
                    s.tekst(regel.trimEnd().replace("\t", "    "))
                }
            }
            s.alinea()
        }
        return s.blokken
    }

    private val KOP = Regex("""^ {0,3}(#{1,6})\s+(.*?)\s*#*$""")
    private val PUNT = Regex("""^(\s*)([-*+]|\d+[.)])\s+(.*)$""")
    private val LIJN = Regex("""^\s*([-*_])(?:\s*\1){2,}\s*$""")
    private val SCHEIDING = Regex("""^\s*\|?\s*:?-+:?\s*(?:\|\s*:?-+:?\s*)*\|?\s*$""")
    private val OPMAAK = Regex(
        """(\*\*|__)(?=\S)(.+?)(?<=\S)\1|(?<![\w*])[*_](?=[^\s*_])(.+?)(?<=[^\s*_])[*_](?![\w*])|`([^`]+)`|!?\[([^\]]*)\]\([^)]*\)"""
    )

    fun markdown(inhoud: String): List<Blok> {
        val s = Schrijver()
        val regels = inhoud.lines()
        var i = 0
        if (regels.first().trim() == "---") { // gegevens bovenaan het bestand, geen tekst
            val eind = regels.drop(1).indexOfFirst { it.trim() == "---" }
            if (eind >= 0) i = eind + 2
        }
        var code = false
        var inspringen = 0
        fun klaar() {
            s.alinea(inspringen = inspringen)
            inspringen = 0
        }
        while (i < regels.size) {
            val regel = regels[i++]
            if (regel.trimStart().startsWith("```")) { klaar(); code = !code; continue }
            if (code) { if (!s.leeg) s.tekst("\n"); s.tekst(regel.ifEmpty { " " }); continue }
            val kop = KOP.matchEntire(regel)
            val punt = PUNT.matchEntire(regel)
            val onder = regels.getOrNull(i).orEmpty().trim()
            when {
                regel.isBlank() || LIJN.matches(regel) -> klaar()
                kop != null -> {
                    klaar()
                    rijk(s, kop.groupValues[2])
                    s.alinea(kop = kop.groupValues[1].length)
                }
                // Kop met een streep eronder
                s.leeg && punt == null && onder.length >= 3 && (onder.all { it == '=' } || onder.all { it == '-' }) -> {
                    rijk(s, regel.trim())
                    s.alinea(kop = if (onder[0] == '=') 1 else 2)
                    i++
                }
                '|' in regel && '|' in onder && SCHEIDING.matches(onder) -> {
                    klaar()
                    val rijen = mutableListOf(rij(regel))
                    i++
                    while (i < regels.size && '|' in regels[i]) rijen += rij(regels[i++])
                    s.tabel(rijen)
                }
                punt != null -> {
                    klaar()
                    val (wit, teken, tekst) = punt.destructured
                    inspringen = 1 + wit.replace("\t", "    ").length / 2
                    s.tekst(if (teken[0].isDigit()) "$teken " else "• ")
                    rijk(s, tekst)
                }
                else -> {
                    if (!s.leeg) s.tekst(" ")
                    rijk(s, regel.trim().removePrefix(">").trim())
                }
            }
        }
        klaar()
        return s.blokken
    }

    private fun rij(regel: String): List<Cel> = regel.trim().removePrefix("|").removeSuffix("|").split('|')
        .map { c -> Cel(Schrijver().also { rijk(it, c.trim()) }.neem()) }

    private fun rijk(s: Schrijver, t: String, vet: Boolean = false, cursief: Boolean = false) {
        var p = 0
        for (m in OPMAAK.findAll(t)) {
            s.tekst(t.substring(p, m.range.first), vet, cursief)
            val g = m.groupValues
            when {
                g[2].isNotEmpty() -> rijk(s, g[2], true, cursief)
                g[3].isNotEmpty() -> rijk(s, g[3], vet, true)
                else -> s.tekst(g[4] + g[5], vet, cursief)
            }
            p = m.range.last + 1
        }
        s.tekst(t.substring(p), vet, cursief)
    }
}
