package nl.documind.app.ui.viewer

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import nl.documind.app.ai.Taal
import nl.documind.app.pdf.woorden
import nl.documind.app.rag.KopHerkenner

/**
 * Eén stuk dat de stem in één keer uitspreekt.
 * @param nr hoeveelste zin van [pagina] (0-based).
 * @param begin hoeveel woorden er op de pagina vóór deze zin staan.
 * @param vervolg vanaf dit woord staat de zin op de volgende pagina; -1 = hij staat helemaal op [pagina].
 * @param gesproken wat de stem zegt, één stuk per woord van [tekst] (zie [Uitspraak]).
 */
data class Voorleeszin(
    val tekst: String, val pagina: Int = 0, val nr: Int = 0, val begin: Int = 0, val vervolg: Int = -1,
    val gesproken: List<String> = Uitspraak.van(tekst.woorden()),
)

/**
 * De tekst van een document zoals je hem wilt horen: zonder kop- en voetregels die op elke pagina terugkomen,
 * en met hele zinnen, ook als ze op de volgende pagina doorlopen.
 *
 * @param paginaTekst geeft de opgeslagen tekst van een pagina (null/leeg = overslaan).
 */
class Voorleestekst(private val aantalPaginas: Int, private val paginaTekst: suspend (Int) -> String?) {
    private val slot = Mutex()
    private val klaar = HashMap<Int, List<Voorleeszin>>()
    /** Pagina waar we midden in een zin begonnen zijn; -1 = geen. */
    private var begonnenOp = -1

    /** Eerste zin om te lezen als je op [pagina] begint; null = vanaf hier geen tekst meer. */
    suspend fun start(pagina: Int): Voorleeszin? = slot.withLock {
        // Hier begin je echt bovenaan de pagina, ook als dat midden in een zin is: anders mis je een stuk
        klaar.remove(begonnenOp)
        begonnenOp = pagina
        verdeel(pagina, metBegin = true).also { klaar[pagina] = it }.firstOrNull()
    } ?: eersteNa(pagina)

    suspend fun volgende(z: Voorleeszin): Voorleeszin? = zinnen(z.pagina).getOrNull(z.nr + 1) ?: eersteNa(z.pagina)

    suspend fun vorige(z: Voorleeszin): Voorleeszin? = zinnen(z.pagina).getOrNull(z.nr - 1)
        ?: (z.pagina - 1 downTo 0).firstNotNullOfOrNull { zinnen(it).lastOrNull() }

    /** De zin op [pagina] waar het woord met nummer [woord] (0-based, geteld vanaf de bovenkant van de pagina) in staat. */
    suspend fun bij(pagina: Int, woord: Int): Voorleeszin? =
        zinnen(pagina).lastOrNull { it.begin <= woord } ?: start(pagina)

    /** De taal van de tekst vanaf [pagina], om de goede stem te kiezen; null = niet te zeggen. */
    suspend fun taal(pagina: Int): String? = Taal.herken((pagina until minOf(pagina + 3, aantalPaginas)).map { paginaTekst(it).orEmpty() }.joinToString("\n"))

    private suspend fun eersteNa(pagina: Int) = (pagina + 1 until aantalPaginas).firstNotNullOfOrNull { p ->
        // Van de vorige pagina af gekomen: het einde van die zin is al gelezen
        if (p == begonnenOp) slot.withLock { klaar.remove(p); begonnenOp = -1 }
        zinnen(p).firstOrNull()
    }

    private suspend fun zinnen(p: Int): List<Voorleeszin> = slot.withLock { klaar.getOrPut(p) { verdeel(p, metBegin = false) } }

    /** [metBegin] = ook het stuk van een zin die op de vorige pagina begon (dat hoort normaal bij die pagina). */
    private suspend fun verdeel(p: Int, metBegin: Boolean): List<Voorleeszin> {
        val (kop, eigen) = kaal(p)
        if (eigen.isBlank()) return emptyList()
        val over = if (metBegin || p == 0) 0 else vervolg(kaal(p - 1).second, eigen)
        val rest = eigen.drop(over)
        val volgende = if (p + 1 < aantalPaginas) kaal(p + 1).second else ""
        val erbij = volgende.take(vervolg(rest, volgende))
        val eigenWoorden = maakSchoon(rest).woorden().size
        var geteld = 0
        val vooraf = maakSchoon(kop).woorden().size + maakSchoon(eigen.take(over)).woorden().size
        return zinnen(if (erbij.isEmpty()) rest else rest.trimEnd() + "\n" + erbij, MAX_TEKENS).mapIndexed { i, zin ->
            val n = zin.woorden().size
            val grens = eigenWoorden - geteld
            Voorleeszin(zin, p, i, vooraf + geteld, if (grens < n) maxOf(0, grens) else -1).also { geteld += n }
        }
    }

    /** De weggelaten kopregels en de rest van de pagina, zonder kop- en voetregels. */
    private suspend fun kaal(p: Int): Pair<String, String> {
        val regels = regels(p)
        val buren = listOf(-2, -1, 1, 2).filter { p + it in 0 until aantalPaginas }.map { it to regels(p + it) }
        fun terugkerend(i: Int, bovenaan: Boolean): Boolean {
            fun rand(r: List<String>) = if (bovenaan) r.take(RANDREGELS) else r.takeLast(RANDREGELS)
            val nummer = buren.any { (verschil, r) -> rand(r).any { telt(regels[i], it, verschil) } }
            return nummer || buren.count { (_, r) -> regels[i] in rand(r) } >= 2
        }
        val boven = (0 until minOf(RANDREGELS, regels.size)).takeWhile { terugkerend(it, true) }.size
        val onder = (0 until minOf(RANDREGELS, regels.size)).takeWhile { terugkerend(regels.lastIndex - it, false) }.size
        // Pagina met alleen zulke regels: dan is dat de tekst
        if (boven + onder >= regels.size) return "" to regels.joinToString("\n")
        return regels.take(boven).joinToString("\n") to regels.subList(boven, regels.size - onder).joinToString("\n")
    }

    private suspend fun regels(p: Int) = paginaTekst(p).orEmpty().lines().map { it.trim() }.filter { it.isNotEmpty() }

    companion object {
        /** Langste stuk voor de stem: korte stukken = snelle start en nauwkeurig markeren. */
        const val MAX_TEKENS = 400
        /** Zoveel regels boven- en onderaan kunnen een kop- of voettekst zijn. */
        private const val RANDREGELS = 3
        /** Korter dan dit is meestal geen echte zin ("art.", "a.", "1.") en gaat samen met de volgende. */
        private const val KORTSTE_ZIN = 40
        /** Verder dan dit op de volgende pagina zoeken we niet naar het einde van een zin. */
        private const val MAX_VERVOLG = 600
        private val EINDE = Regex("(?<=[.!?;:])\\s+")
        private val GETAL = Regex("\\d+")
        /** "a.", "1°.", "–": begin van een onderdeel, dus geen vervolg van de vorige regel. */
        private val OPSOMMING = Regex("^(?:(?:\\p{L}|\\d{1,2})[.)°]|[-–—•]\\s).*")

        /** Plekken (de spaties) waar een zin eindigt; niet na "art." of "nr.". */
        private fun eindes(tekst: String): Sequence<IntRange> = EINDE.findAll(tekst).map { it.range }.filterNot { r ->
            Uitspraak.gaatVerder(tekst.take(r.first).takeLastWhile { !it.isWhitespace() }, tekst.substring(r.last + 1))
        }

        /** Zelfde regel met een paginanummer dat meetelt: "Staatsblad 2018 290 38" en, [verschil] pagina's verder, "… 39". */
        private fun telt(regel: String, ander: String, verschil: Int): Boolean {
            if (regel.replace(GETAL, "#") != ander.replace(GETAL, "#") || KopHerkenner.herken(regel) != null) return false
            val paren = GETAL.findAll(regel).map { it.value.toLongOrNull() ?: 0 }.toList() zip GETAL.findAll(ander).map { it.value.toLongOrNull() ?: 0 }.toList()
            return paren.count { (a, b) -> a != b } == 1 && paren.all { (a, b) -> a == b || b - a == verschil.toLong() }
        }

        /** Hoeveel tekens van [volgende] nog bij de laatste zin van [vorige] horen; 0 = daar begint een nieuwe zin. */
        internal fun vervolg(vorige: String, volgende: String): Int {
            val laatste = vorige.trimEnd().lines().last()
            val eerste = volgende.lines().first()
            if (laatste.isEmpty() || eerste.isEmpty() || laatste.last() in ".!?;:" && !Uitspraak.gaatVerder(laatste.woorden().last(), eerste) || KopHerkenner.herken(laatste) != null) return 0
            if (KopHerkenner.herken(eerste) != null || OPSOMMING.matches(eerste)) return 0
            // Een korte regel zonder punt is eerder een titel, tenzij het duidelijk verdergaat met een kleine letter
            if (!eerste.first().isLowerCase() && laatste.length < KORTSTE_ZIN) return 0
            val einde = eindes("$volgende ").firstOrNull()?.first ?: return 0
            return if (einde <= MAX_VERVOLG) einde else 0
        }

        /**
         * Verdeelt tekst in zinnen (ook na ; en :), elk hoogstens [max] tekens.
         * Heel korte stukjes worden samengevoegd met de volgende zin.
         */
        fun zinnen(tekst: String, max: Int): List<String> {
            val schoon = maakSchoon(tekst)
            if (schoon.isEmpty()) return emptyList()
            val uit = mutableListOf<String>()
            val buffer = StringBuilder()
            var vanaf = 0
            for (einde in eindes(schoon).plusElement(schoon.length..schoon.length)) {
                val deel = schoon.substring(vanaf, einde.first)
                vanaf = einde.last + 1
                if (buffer.isNotEmpty()) buffer.append(' ')
                buffer.append(deel)
                if (buffer.length >= KORTSTE_ZIN) { uit += knip(buffer.toString(), max); buffer.clear() }
            }
            if (buffer.isNotEmpty()) uit += knip(buffer.toString(), max)
            return uit
        }

        /** Afbrekingen herstellen en regeleinden binnen een zin (uit de PDF) vervangen door spaties. */
        fun maakSchoon(tekst: String) =
            tekst.replace(Regex("-\\s*\\n\\s*(?=\\p{Ll})"), "").replace(Regex("\\s*\\n\\s*"), " ").trim()

        /**
         * Knipt lange tekst in stukken van hoogstens [max] tekens, bij voorkeur na een zin.
         * Regeleinden binnen een zin (uit de PDF) worden spaties, zodat de stem niet hapert.
         */
        fun knip(tekst: String, max: Int): List<String> {
            val schoon = maakSchoon(tekst)
            if (schoon.length <= max) return listOf(schoon)
            val uit = mutableListOf<String>()
            var rest = schoon
            while (rest.length > max) {
                val stuk = rest.take(max)
                val knip = eindes(stuk).lastOrNull()?.first?.takeIf { it > max / 3 }
                    ?: stuk.lastIndexOf(' ').takeIf { it > 0 }
                    ?: max
                uit += rest.take(knip).trim()
                rest = rest.drop(knip).trim()
            }
            if (rest.isNotEmpty()) uit += rest
            return uit
        }
    }
}
