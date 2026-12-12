package nl.documind.app.data

import nl.documind.app.rag.Kop
import java.io.File

/**
 * Beheert de PDF-bestanden in de app-privé map (andere apps kunnen daar niet bij).
 * In de database staat alleen een relatief pad, bijv. "documenten/3f2a….pdf".
 *
 * @param basismap normaal `context.filesDir`; in tests een tijdelijke map.
 * @param ruimteMeter geeft de bruikbare vrije ruimte in bytes (in de app: via StorageManager).
 */
class DocumentOpslag(
    private val basismap: File,
    private val ruimteMeter: () -> Long = { @Suppress("UsableSpace") basismap.usableSpace },
) {

    fun padVoor(hash: String): String = "$MAP/$hash.pdf"

    fun bestand(pad: String): File = File(basismap, pad)

    /** Vrije ruimte op de opslag waar de documenten staan, in bytes. */
    fun vrijeRuimte(): Long = ruimteMeter()

    fun verwijder(pad: String): Boolean {
        koppenBestand(pad).delete()
        return bestand(pad).let { !it.exists() || it.delete() }
    }

    /** Koppen uit het oorspronkelijke (Word-)bestand, naast de PDF die de app ervan maakte. Een PDF kan die zelf niet onthouden. */
    private fun koppenBestand(pad: String) = File(basismap, "$pad.koppen")

    fun bewaarKoppen(pad: String, koppen: List<Kop>) =
        koppenBestand(pad).writeText(koppen.joinToString("\n") { "${it.niveau}\t${it.paginaNr}\t${it.titel}" })

    fun leesKoppen(pad: String): List<Kop> {
        val bestand = koppenBestand(pad).takeIf { it.isFile } ?: return emptyList()
        return bestand.readLines().map { it.split('\t', limit = 3) }.filter { it.size == 3 }.map { (niveau, pagina, titel) -> Kop(niveau.toInt(), titel, pagina.toInt()) }
    }

    /**
     * Nieuw tijdelijk bestand voor een import, in dezelfde opslag als de documenten
     * (niet in de cache: anders telt Android het verplaatste bestand later als cache mee).
     * Oude restanten van een afgebroken import worden eerst opgeruimd.
     */
    fun nieuwTijdelijkBestand(): File {
        val map = File(basismap, TIJDELIJK).apply { mkdirs() }
        val uurGeleden = System.currentTimeMillis() - 60 * 60 * 1000
        map.listFiles()?.filter { it.lastModified() < uurGeleden }?.forEach { it.delete() }
        return File.createTempFile("import", ".pdf", map)
    }

    companion object {
        private const val MAP = "documenten"
        private const val TIJDELIJK = "import-tijdelijk"
        /** Altijd minstens zoveel ruimte vrij laten voor het systeem en de app zelf. */
        const val RESERVE_BYTES = 50L * 1024 * 1024

        /**
         * Vrije ruimte zoals Android hem ziet, inclusief tijdelijke bestanden (cache) van apps
         * die Android zelf kan opruimen. Valt terug op de gewone vrije ruimte als dat niet lukt.
         */
        fun androidRuimteMeter(context: android.content.Context, map: File): () -> Long = {
            val sm = context.getSystemService(android.os.storage.StorageManager::class.java)
            runCatching { sm.getAllocatableBytes(sm.getUuidForPath(map)) }
                .getOrElse { @Suppress("UsableSpace") map.usableSpace }
        }
    }
}
