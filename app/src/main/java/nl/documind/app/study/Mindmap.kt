package nl.documind.app.study

import nl.documind.app.rag.Kop

/** Eén onderdeel van de mindmap. [nr] 0 = het document zelf, daarna de koppen op volgorde. */
class Knoop(val nr: Int, val titel: String, val paginaNr: Int, val diepte: Int) {
    val kinderen = mutableListOf<Knoop>()
}

/** Plaats van een zichtbaar onderdeel: kolom = [Knoop.diepte], [rij] telt van boven naar beneden (kan half zijn). */
data class Plek(val knoop: Knoop, val rij: Float, val ouder: Int?)

/** Mindmap uit de koppen van een document; zonder AI. */
object Mindmap {

    fun bouw(titel: String, koppen: List<Kop>): Knoop {
        val wortel = Knoop(0, titel, 0, 0)
        val pad = ArrayDeque(listOf(0 to wortel)) // van het document tot de huidige kop, met hun niveau
        koppen.forEachIndexed { i, k ->
            while (pad.size > 1 && pad.last().first >= k.niveau) pad.removeLast()
            val ouder = pad.last().second
            val knoop = Knoop(i + 1, k.titel, k.paginaNr, ouder.diepte + 1)
            ouder.kinderen += knoop
            pad += k.niveau to knoop
        }
        return wortel
    }

    /** Elk uiteinde krijgt een eigen rij; een onderdeel met uitgeklapte kinderen staat er midden voor. */
    fun plaats(wortel: Knoop, open: Set<Int>): List<Plek> {
        val uit = mutableListOf<Plek>()
        var rij = 0
        fun zet(k: Knoop, ouder: Int?): Float {
            val plek = uit.size
            uit += Plek(k, 0f, ouder)
            val kinderen = if (k.nr in open) k.kinderen.map { zet(it, k.nr) } else emptyList()
            val eigen = if (kinderen.isEmpty()) (rij++).toFloat() else (kinderen.first() + kinderen.last()) / 2
            uit[plek] = Plek(k, eigen, ouder)
            return eigen
        }
        zet(wortel, null)
        return uit
    }
}
