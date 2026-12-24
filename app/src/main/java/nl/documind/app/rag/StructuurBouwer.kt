package nl.documind.app.rag

/** Een herkende kop: [niveau] 1 = Boek … 7 = Artikel. */
data class Kop(val niveau: Int, val titel: String, val paginaNr: Int)

/** Een stuk tekst van ± [StructuurBouwer.DOEL_WOORDEN] woorden met de pagina's en de kop-context. */
data class Stuk(val paginaVan: Int, val paginaTot: Int, val context: String, val tekst: String)

/**
 * Herkent koppen in Nederlandse en Engelse (wet)teksten op basis van het begin van een regel.
 * Bewust voorzichtig: liever een kop missen dan lopende tekst als kop zien.
 */
object KopHerkenner {
    // Volgorde = niveau. Koppen beginnen met een hoofdletter; lopende tekst ("artikel 5 van…") niet.
    private val NUMMER = """(?:\d+[a-z]?(?:\.\d+[a-z]?)*|[IVXLC]+)"""
    // Na het nummer: niets, of een naam met een hoofdletter, eventueel na een punt of streepje ("Titel 1. Naam", "Hoofdstuk 1 – Naam").
    // Dus niet ", tweede lid", ".15," of "van deze toelichting…" (lopende tekst gaat verder met een kleine letter).
    private val NA = """(?:\.?\s+(?:[–—-]\s+)?\p{Lu}.*|\.)?"""
    private val NAAM = """(?:[.:]?\s+(?:[–—-]\s+)?\p{Lu}[^.]*|\.)?"""
    private val patronen: List<Pair<Int, Regex>> = listOf(
        // Toelichting en bijlagen staan ná de artikelen: ze sluiten het laatste hoofdstuk af
        1 to Regex("""^(?:(?:Nota|Memorie) van toelichting|(?:NOTA|MEMORIE) VAN TOELICHTING|TOELICHTING)$"""),
        // Zonder punt in de naam: "Bijlage V Artikel 16.40 Ow" is een cel uit een omzettingstabel
        2 to Regex("""^Bijlage\s+$NUMMER(?:[.:]?\s+\p{Lu}[^.]*|\.)?$"""),
        2 to Regex("""^Bijlage\s+[–—-]\s+\p{Lu}[^.]*$"""),
        2 to Regex("""^BIJLAGE\s+$NUMMER(?:\P{Ll}*)$"""), // in hoofdletters: de hele regel, anders is het een tabelcel
        1 to Regex("""^(?:Boek|BOEK)\s+$NUMMER$NA$"""),
        2 to Regex("""^(?:Deel|DEEL)\s+$NUMMER$NA$"""),
        3 to Regex("""^(?:Hoofdstuk|HOOFDSTUK)\s+$NUMMER$NA$"""),
        4 to Regex("""^(?:Titel|TITEL)\s+$NUMMER$NA$"""),
        5 to Regex("""^(?:Afdeling|AFDELING)\s+$NUMMER$NA$"""),
        6 to Regex("""^(?:Paragraaf\s+|PARAGRAAF\s+|§\s*)$NUMMER$NA$"""),
        // Engels; zonder punt in de naam, want "Section 4 The council shall decide." is lopende tekst
        1 to Regex("""^(?:Book|BOOK)\s+$NUMMER$NAAM$"""),
        2 to Regex("""^(?:Part|PART|Appendix|APPENDIX|Annex|ANNEX)\s+(?:$NUMMER|[A-Z])$NAAM$"""),
        3 to Regex("""^(?:Chapter|CHAPTER)\s+$NUMMER$NAAM$"""),
        6 to Regex("""^(?:Section|SECTION)\s+$NUMMER$NAAM$"""),
        7 to Regex("""^(?:Article|ARTICLE)\s+$NUMMER$NAAM$"""),
        7 to Regex("""^(?:Artikel|ARTIKEL)\s+$NUMMER(?:\s*\(.*)?$NA$"""),
    )

    /** De kop in deze regel, of null. Het paginanummer vult de aanroeper in. */
    fun herken(regel: String): Pair<Int, String>? {
        val r = regel.trim().replace(Regex("\\s+"), " ")
        if (r.length !in 5..140) return null
        // Wijzigingsopdrachten en lopende zinnen: "Artikel 10.7 wordt als volgt gewijzigd:"
        if (r.endsWith(":") || r.endsWith(",") || r.endsWith(";")) return null
        if ("....." in r) return null // regel uit een inhoudsopgave: "Hoofdstuk 1 Naam.......5"
        if (r.contains(" wordt ") || r.contains(" komt te luiden")) return null
        for ((niveau, patroon) in patronen) {
            if (patroon.matches(r)) return niveau to netjes(r)
        }
        return null
    }

    /** Loopt deze kop door op de volgende regel? (afbreekstreepje of voegwoord aan het eind, of een haakje dat nog open staat) */
    fun looptDoor(kop: String): Boolean = kop.endsWith("-") || kop.endsWith(" en") || kop.endsWith(" of") || kop.endsWith(" and") || kop.count { it == '(' } > kop.count { it == ')' }

    /** Alleen een label en nummer ("HOOFDSTUK 1")? Dan staat de naam meestal op de volgende regel. */
    fun isKaal(titel: String): Boolean = titel.split(' ').size <= 2 && titel != "Toelichting"

    /** Alles in hoofdletters (en er zijn letters)? */
    fun alleenHoofdletters(tekst: String): Boolean =
        tekst.filter { it.isLetter() }.let { it.isNotEmpty() && it.none { c -> c.isLowerCase() } }

    private val LABELS = setOf("boek", "deel", "bijlage", "hoofdstuk", "titel", "afdeling", "paragraaf", "artikel", "book", "part", "appendix", "annex", "chapter", "section", "article")

    /**
     * Alleen bij tekst in hoofdletters: gewone zinsopbouw.
     * "AFDELING 3.1 AANWIJZING VAN RIJKSWATEREN" → "Afdeling 3.1 Aanwijzing van rijkswateren".
     */
    fun netjes(titel: String): String {
        val kort = titel.take(120)
        if (!alleenHoofdletters(kort)) return kort
        val w = kort.removeSuffix(".").lowercase().split(' ').toMutableList()
        val label = w[0] in LABELS
        for (i in w.indices) {
            val cijfer = w[i].removeSuffix(".") // "CHAPTER I. NAME"
            val romeins = cijfer.isNotEmpty() && cijfer.all { it in "ivxlc" } && cijfer != "ill" && cijfer != "civil"
            // Romeinse cijfers: altijd direct na een label ("Artikel I"), elders vanaf 2 letters
            if (romeins && (cijfer.length > 1 || (label && i == 1))) w[i] = w[i].uppercase()
        }
        w[0] = w[0].replaceFirstChar { it.uppercase() }
        // Na "Afdeling 3.1" begint de naam ook met een hoofdletter
        if (w[0].lowercase() in LABELS && w.size > 2 && w[2] != "bij") w[2] = w[2].replaceFirstChar { it.uppercase() }
        return w.joinToString(" ")
    }
}

/**
 * Leest de pagina's van een document één voor één en maakt:
 * - een inhoudsopgave ([Kop]);
 * - tekststukken ([Stuk]) van ± 400 woorden, afgebroken bij een zinseinde of vóór een nieuwe kop.
 *
 * @param bekend koppen die al vaststaan (uit een Word-bestand). Zonder zoekt [KopHerkenner] ze in de tekst.
 */
class StructuurBouwer(bekend: List<Kop> = emptyList()) {
    /** Eén kop is meestal alleen de titel van het document: dan levert zoeken in de tekst meer op. */
    private val bekend = bekend.takeIf { it.size >= 2 }?.groupBy { it.paginaNr }
    private val koppen = mutableListOf<Kop>()
    private val stukken = mutableListOf<Stuk>()

    // Huidige kop-context: niveau → titel (bijv. 3 → "Hoofdstuk 10", 5 → "Afdeling 10.3")
    private val pad = sortedMapOf<Int, String>()

    // Stuk in opbouw
    private val woorden = mutableListOf<String>()
    private var stukVan = -1
    private var stukTot = -1
    private var stukContext = ""

    /** Laatste kop + de ruwe regel(s), als de naam mogelijk op de volgende regel doorloopt. */
    private var wachtOpVervolg: Pair<Kop, String>? = null

    fun voegPaginaToe(paginaNr: Int, tekst: String) {
        val koppenVoorPagina = koppen.size
        var gewoneWoorden = 0

        val regels = tekst.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val vast = bekend?.let { zoekBekende(it[paginaNr].orEmpty(), regels) }
        for ((i, regel) in regels.withIndex()) {

            // Kop loopt door op de volgende regel:
            //  "HOOFDSTUK 1" + "ALGEMENE BEPALINGEN", of "AFDELING 3.2 … BEPERKINGENGE-" + "BIEDEN"
            val vorige = wachtOpVervolg
            if (vorige != null) {
                wachtOpVervolg = null
                val (kopVorige, ruw) = vorige
                val afgebroken = ruw.endsWith("-")
                val past = KopHerkenner.herken(regel) == null && regel.length <= 80 && (!regel.endsWith(".") || KopHerkenner.alleenHoofdletters(regel)) &&
                    (KopHerkenner.isKaal(kopVorige.titel) || KopHerkenner.looptDoor(ruw) ||
                        (KopHerkenner.alleenHoofdletters(ruw) && KopHerkenner.alleenHoofdletters(regel)))
                if (past) {
                    val samenRuw = if (afgebroken) ruw.dropLast(1) + regel else "$ruw $regel"
                    val samen = kopVorige.copy(titel = KopHerkenner.netjes(samenRuw).take(120))
                    koppen[koppen.lastIndex] = samen
                    pad[samen.niveau] = kort(samen.titel)
                    if (woorden.size < MIN_WOORDEN) stukContext = pad.values.joinToString(" › ")
                    // Eindigen de koppen op een punt ("CHAPTER I." + "NAAM" + "VERVOLG."), dan loopt de naam door tot die punt
                    val totPunt = samenRuw.split(' ')[1].endsWith(".") && !samenRuw.endsWith(".") && KopHerkenner.alleenHoofdletters(samenRuw)
                    if ((KopHerkenner.looptDoor(samenRuw) || totPunt) && samenRuw.length < 200) wachtOpVervolg = samen to samenRuw
                    voegWoordenToe(regel, paginaNr)
                    continue
                }
            }

            val kop = if (vast != null) vast[i]?.let { it.niveau to it.titel.take(120) } else KopHerkenner.herken(regel)
            if (kop != null) {
                val (niveau, titel) = kop
                if (koppen.lastOrNull()?.titel != titel) { // herhaalde kop (bijv. bovenaan elke pagina) overslaan
                    // Nieuwe kop: lopend stuk afsluiten als het al redelijk groot is
                    if (woorden.size >= MIN_WOORDEN) sluitStuk()
                    val k = Kop(niveau, titel, paginaNr)
                    koppen += k
                    pad.keys.filter { it >= niveau }.forEach { pad.remove(it) }
                    pad[niveau] = kort(titel)
                    // Stuk bevat nog bijna niets (alleen koppen)? Dan hoort het bij deze, diepere kop.
                    if (woorden.isNotEmpty()) stukContext = pad.values.joinToString(" › ")
                    val ruw = regel.replace(Regex("\\s+"), " ")
                    if (vast == null && (KopHerkenner.isKaal(titel) || KopHerkenner.looptDoor(ruw) || KopHerkenner.alleenHoofdletters(ruw))) {
                        wachtOpVervolg = k to ruw
                    }
                }
            } else {
                gewoneWoorden += regel.split(' ').count { it.isNotBlank() }
            }
            voegWoordenToe(regel, paginaNr)
        }

        // Pagina met (bijna) alleen koppen = de inhoudsopgave in het document zelf → niet meetellen
        val nieuw = koppen.size - koppenVoorPagina
        if (vast == null && nieuw >= INHOUD_MIN_KOPPEN && gewoneWoorden < nieuw * INHOUD_MAX_WOORDEN_PER_KOP) {
            repeat(nieuw) { koppen.removeAt(koppen.lastIndex) }
            wachtOpVervolg = null
        }
    }

    /** Op welke regel elke bekende kop van deze pagina begint. Een lange kop staat op meer regels. */
    private fun zoekBekende(koppen: List<Kop>, regels: List<String>): Map<Int, Kop> {
        fun kaal(t: String) = t.filter { it.isLetterOrDigit() }
        val gevonden = mutableMapOf<Int, Kop>()
        var vanaf = 0
        for (k in koppen) {
            val doel = kaal(k.titel)
            val i = (vanaf until regels.size).firstOrNull { begin ->
                var samen = ""
                var r = begin
                while (r < regels.size && samen.length < doel.length) samen += kaal(regels[r++])
                samen.isNotEmpty() && (samen == doel || r == regels.size && doel.startsWith(samen)) // of hij loopt door op de volgende pagina
            } ?: continue
            gevonden[i] = k
            vanaf = i + 1
        }
        return gevonden
    }

    private fun voegWoordenToe(regel: String, paginaNr: Int) {
        for (w in regel.split(' ')) {
            if (w.isBlank()) continue
            if (woorden.isEmpty()) {
                stukVan = paginaNr
                stukContext = pad.values.joinToString(" › ")
            }
            woorden += w
            stukTot = paginaNr
            val zinsEinde = w.endsWith('.') || w.endsWith('?') || w.endsWith('!')
            if ((woorden.size >= DOEL_WOORDEN && zinsEinde) || woorden.size >= MAX_WOORDEN) sluitStuk()
        }
    }

    private fun sluitStuk() {
        if (woorden.isEmpty()) return
        stukken += Stuk(stukVan, stukTot, stukContext, woorden.joinToString(" "))
        woorden.clear()
    }

    /** Klaar: rondt het laatste stuk af en geeft alles terug. */
    fun resultaat(): Pair<List<Kop>, List<Stuk>> {
        sluitStuk()
        return koppen.toList() to stukken.toList()
    }

    private fun kort(titel: String) = if (titel.length <= 60) titel else titel.take(57) + "…"

    companion object {
        /** Ophogen als de herkenning verbetert: dan deelt de app alle documenten opnieuw in. */
        const val VERSIE = 10

        const val DOEL_WOORDEN = 400
        const val MAX_WOORDEN = 550
        const val MIN_WOORDEN = 150

        /** Inhoudsopgave-pagina: minstens zoveel koppen, met weinig gewone tekst ertussen. */
        const val INHOUD_MIN_KOPPEN = 8
        const val INHOUD_MAX_WOORDEN_PER_KOP = 4
    }
}
