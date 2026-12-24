package nl.documind.app.ui.viewer

import nl.documind.app.ai.Taal

/**
 * Maakt van geschreven tekst wat de stem moet zeggen: "art. 5" → "artikel 5", "20 m2" → "20 vierkante meter".
 * De stem kent zelf maar een paar Nederlandse afkortingen (bijv., blz., enz.). Andere talen dan Nederlands en Engels blijven zoals ze zijn.
 */
object Uitspraak {
    /** Hierna komt altijd nog iets ("art. 5", "dhr. Jansen"): de punt is nooit het einde van een zin. */
    private val NOOIT_EINDE = mapOf(
        "art." to "artikel", "artt." to "artikelen", "nr." to "nummer", "nrs." to "nummers", "stb." to "Staatsblad",
        "stcrt." to "Staatscourant", "trb." to "Tractatenblad", "jo." to "juncto", "bijv." to "bijvoorbeeld", "bv." to "bijvoorbeeld",
        "blz." to "bladzijde", "dhr." to "de heer", "mevr." to "mevrouw", "mr." to "meester", "dr." to "doctor", "drs." to "doctorandus",
        "ir." to "ingenieur", "prof." to "professor", "ca." to "circa", "evt." to "eventueel", "incl." to "inclusief", "excl." to "exclusief",
        "resp." to "respectievelijk", "max." to "maximaal", "vgl." to "vergelijk", "m.b.t." to "met betrekking tot", "i.v.m." to "in verband met",
        "i.p.v." to "in plaats van", "d.m.v." to "door middel van", "m.u.v." to "met uitzondering van", "m.i.v." to "met ingang van",
        "t.a.v." to "ten aanzien van", "t.o.v." to "ten opzichte van", "t.b.v." to "ten behoeve van", "o.b.v." to "op basis van",
        "o.g.v." to "op grond van", "i.h.k.v." to "in het kader van", "n.a.v." to "naar aanleiding van", "d.w.z." to "dat wil zeggen",
        "m.a.w." to "met andere woorden", "o.a." to "onder andere", "m.n." to "met name", "z.g." to "zogenaamde", "zgn." to "zogenaamde",
    )
    /** Kan ook het laatste woord van een zin zijn; dan begint het volgende woord met een hoofdletter. */
    private val SOMS_EINDE = mapOf(
        "enz." to "enzovoort", "etc." to "et cetera", "e.d." to "en dergelijke", "e.v." to "en verder", "a.u.b." to "alstublieft",
        "z.s.m." to "zo snel mogelijk", "n.v.t." to "niet van toepassing", "jl." to "jongstleden", "a.s." to "aanstaande",
    )
    private val ZONDER_PUNT = mapOf("t/m" to "tot en met", "en/of" to "en of", "m2" to "vierkante meter", "m²" to "vierkante meter", "m3" to "kubieke meter", "m³" to "kubieke meter", "km2" to "vierkante kilometer", "km²" to "vierkante kilometer")
    /** Alleen na een getal: "5 km", maar niet "het punt m". */
    private val MATEN = mapOf("mm" to "millimeter", "cm" to "centimeter", "m" to "meter", "km" to "kilometer", "ha" to "hectare", "kg" to "kilogram", "g" to "gram", "km/h" to "kilometer per uur", "km/u" to "kilometer per uur", "kw" to "kilowatt", "db" to "decibel")
    private val AFKORTINGEN = NOOIT_EINDE + SOMS_EINDE

    private val ENGELS_NOOIT_EINDE = mapOf(
        "mr." to "mister", "mrs." to "missus", "dr." to "doctor", "prof." to "professor", "e.g." to "for example", "i.e." to "that is",
        "vs." to "versus", "approx." to "approximately", "fig." to "figure", "figs." to "figures", "sec." to "section", "art." to "article", "pp." to "pages",
        "incl." to "including", "excl." to "excluding", "max." to "maximum",
    )
    private val ENGELS = ENGELS_NOOIT_EINDE + mapOf(
        "etc." to "et cetera", "a.m." to "a m", "p.m." to "p m", "m2" to "square metres", "m²" to "square metres", "m3" to "cubic metres", "m³" to "cubic metres",
        "km2" to "square kilometres", "km²" to "square kilometres", "and/or" to "and or",
    )
    private val ENGELSE_MATEN = mapOf("mm" to "millimetres", "cm" to "centimetres", "m" to "metres", "km" to "kilometres", "kg" to "kilograms", "g" to "grams", "km/h" to "kilometres per hour", "kw" to "kilowatts")

    /** Haakjes en aanhalingstekens om een woord heen, en leestekens erachter. */
    private val WOORD = Regex("^([(\\[\"'“‘„]*)(.*?)([)\\]\"'”’,;:?!]*)$")
    private val ARTIKEL = Regex("(sub)?(artikel(en)?|artt?\\.|afdeling(en)?|paragra(af|fen))", RegexOption.IGNORE_CASE)
    /** "4.101": zou anders "vierduizend honderdeen" worden. */
    private val NUMMER = Regex("(\\d+)\\.(\\d.*)")
    private val VERBINDING = setOf("en", "of", "tot", "met", "t/m", "tot en met")
    private val RANGNUMMER = Regex("(\\d{1,2})°\\.?")
    private val VOORLETTERS = Regex("(\\p{Lu}\\.)+")

    /** Staat de punt achter [woord] in het midden van de zin die met [volgend] verdergaat? */
    fun gaatVerder(woord: String, volgend: String): Boolean {
        val kern = WOORD.find(woord)!!.groupValues[2]
        if (!woord.endsWith(kern)) return false // "enz.;" en "(art. 5.)": het leesteken erachter telt
        val klein = kern.lowercase()
        return klein in NOOIT_EINDE || klein in ENGELS_NOOIT_EINDE || klein == "no." && volgend.firstOrNull()?.isDigit() == true || VOORLETTERS.matches(kern) && volgend.firstOrNull()?.isUpperCase() == true ||
            klein in SOMS_EINDE && volgend.firstOrNull()?.isUpperCase() == false
    }

    /** Wat de stem zegt, voor elk woord van [woorden] één stuk tekst, zodat het markeren blijft kloppen. */
    fun van(woorden: List<String>, eigen: Map<String, String> = emptyMap(), taal: String = Taal.NEDERLANDS): List<String> {
        if (taal != Taal.NEDERLANDS) return inAndereTaal(woorden, eigen, taal == Taal.ENGELS)
        var artikel = false
        return woorden.mapIndexed { i, woord ->
            val (voor, kern, na) = WOORD.find(woord)!!.destructured
            val klein = kern.lowercase()
            val naGetal = i > 0 && woorden[i - 1].last().isDigit()
            val nummer = NUMMER.matchEntire(kern)
            artikel = ARTIKEL.matches(kern) || artikel && (kern.firstOrNull()?.isDigit() == true || klein in VERBINDING)
            // Een afkorting aan het eind van de zin houdt zijn punt, voor de juiste toon
            val punt = if (i == woorden.lastIndex && kern.endsWith('.')) "." else ""
            val uit = eigen[klein] ?: eigen[klein.removeSuffix(".")]?.plus(punt)
                ?: AFKORTINGEN[klein]?.plus(punt)
                ?: ZONDER_PUNT[klein.removeSuffix(".")]?.plus(if (kern.endsWith('.')) "." else "")
                ?: MATEN[klein.removeSuffix(".")]?.takeIf { naGetal }?.plus(if (kern.endsWith('.')) "." else "")
                ?: RANGNUMMER.matchEntire(kern)?.takeIf { woorden.getOrNull(i + 1)?.startsWith("C") != true }?.let { it.groupValues[1] + "," }
                ?: nummer?.takeIf { artikel }?.let { "${it.groupValues[1]} punt ${it.groupValues[2]}" }
            if (uit == null) woord else voor + uit + na
        }
    }

    /** Alleen de eigen uitspraak van de gebruiker, en voor Engels een korte lijst afkortingen. */
    private fun inAndereTaal(woorden: List<String>, eigen: Map<String, String>, engels: Boolean) = woorden.mapIndexed { i, woord ->
        val (voor, kern, na) = WOORD.find(woord)!!.destructured
        val klein = kern.lowercase()
        val punt = if (i == woorden.lastIndex && kern.endsWith('.')) "." else ""
        val uit = eigen[klein] ?: eigen[klein.removeSuffix(".")]?.plus(punt) ?: if (!engels) null else
            ENGELS[klein]?.plus(punt)
                ?: ENGELS[klein.removeSuffix(".")]?.plus(punt)
                ?: "number".takeIf { klein == "no." && woorden.getOrNull(i + 1)?.first()?.isDigit() == true }
                ?: ENGELSE_MATEN[klein.removeSuffix(".")]?.takeIf { i > 0 && woorden[i - 1].last().isDigit() }?.plus(punt)
        if (uit == null) woord else voor + uit + na
    }
}
