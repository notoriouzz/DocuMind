package nl.documind.app.invoer

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.util.zip.ZipFile

/** Een stukje tekst met dezelfde opmaak. */
data class Loop(val tekst: String, val vet: Boolean = false, val cursief: Boolean = false)

data class Cel(val tekst: List<Loop>, val breedte: Int = 1)

/** Een document in blokken, los van het bestandstype. [PdfMaker] zet ze op pagina's. */
sealed interface Blok {
    /** @param kop 0 = gewone tekst, 1–6 = kop, [TITEL] = titel van het document (groot, maar geen hoofdstuk). */
    data class Alinea(val tekst: List<Loop>, val kop: Int = 0, val inspringen: Int = 0) : Blok
    data class Tabel(val rijen: List<List<Cel>>) : Blok
    class Afbeelding(val bytes: ByteArray) : Blok
    data object NieuwePagina : Blok

    companion object {
        const val TITEL = -1
    }
}

/** Het bestand is met een wachtwoord of DRM beveiligd. */
class BeveiligdException : IOException("beveiligd")

/** Leest Word, OpenDocument, RTF, tekst, Markdown, HTML en EPUB. Kijkt naar de inhoud, niet alleen naar de naam. */
object Bestandslezer {

    /** Voor de bestandskiezer: andere bestanden zijn daar grijs. */
    val SOORTEN = arrayOf(
        "application/pdf", "application/msword", "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.template", "application/vnd.ms-word.document.macroEnabled.12",
        "application/vnd.oasis.opendocument.text", "application/rtf", "application/epub+zip", "application/xhtml+xml",
        "text/plain", "text/markdown", "text/x-markdown", "text/html", "text/rtf", "image/*",
    )

    /** Deze achtervoegsels horen niet in de titel. */
    val ACHTERVOEGSEL = Regex("""\.(?:pdf|docx?|docm|dotx?|odt|ott|rtf|txt|text|md|markdown|html?|xhtml|epub)$""", RegexOption.IGNORE_CASE)

    private val HTML_NAAM = Regex("""\.x?html?$""", RegexOption.IGNORE_CASE)
    private val HTML_BEGIN = Regex("""^\W{0,4}(?:<\?xml[^>]*>\s*)?<(?:!doctype html|html)""", RegexOption.IGNORE_CASE)
    private val MARKDOWN_NAAM = Regex("""\.(?:md|markdown)$""", RegexOption.IGNORE_CASE)
    private val TEKENSET = Regex("""charset\s*=\s*["']?([\w-]+)""", RegexOption.IGNORE_CASE)

    val WINDOWS: Charset = Charset.forName("windows-1252")

    /** Grens tegen enorme of kwaadaardige bestanden; ruim genoeg voor duizenden pagina's tekst. */
    const val MAX_BYTES = 60 * 1024 * 1024

    fun isPdf(bestand: File, naam: String): Boolean =
        naam.endsWith(".pdf", ignoreCase = true) || "%PDF-" in String(begin(bestand), Charsets.ISO_8859_1)

    /**
     * @throws BeveiligdException als er een wachtwoord op zit
     * @throws IOException als het geen leesbaar document is
     */
    fun lees(bestand: File, naam: String): List<Blok> {
        val begin = String(begin(bestand), Charsets.ISO_8859_1)
        val blokken = when {
            begin.startsWith("PK") -> ZipFile(bestand).use { leesZip(it) }
            begin.startsWith("\u00D0\u00CF\u0011\u00E0") -> OudeWordLezer.lees(klein(bestand))
            begin.trimStart().startsWith("{\\rtf") -> RtfLezer(klein(bestand)).lees()
            HTML_NAAM.containsMatchIn(naam) || HTML_BEGIN.containsMatchIn(begin) -> HtmlLezer.lees(naarTekst(klein(bestand), html = true))
            MARKDOWN_NAAM.containsMatchIn(naam) -> TekstLezer.markdown(naarTekst(klein(bestand)))
            else -> TekstLezer.tekst(naarTekst(klein(bestand)))
        }
        if (blokken.none { it != Blok.NieuwePagina }) throw IOException("geen tekst")
        return blokken
    }

    private fun leesZip(zip: ZipFile): List<Blok> = when {
        zip.getEntry("content.xml") != null -> OdtLezer(zip).lees()
        zip.getEntry("META-INF/container.xml") != null -> EpubLezer.lees(zip)
        else -> DocxLezer(zip).lees()
    }

    private fun begin(bestand: File): ByteArray = bestand.inputStream().use { it.leesHoogstens(1024) }

    private fun klein(bestand: File): ByteArray {
        if (bestand.length() > MAX_BYTES) throw IOException("te groot")
        return bestand.readBytes()
    }

    /** UTF-16 of UTF-8 (met of zonder kenmerk vooraan); anders de oude Windows-codering. */
    fun naarTekst(bytes: ByteArray, html: Boolean = false): String {
        fun b(i: Int) = bytes.getOrElse(i) { 0 }.toInt() and 0xFF
        if (b(0) == 0xFF && b(1) == 0xFE) return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
        if (b(0) == 0xFE && b(1) == 0xFF) return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        // Nul-bytes: geen tekst, maar een foto, programma of ander bestand
        if ((0 until minOf(bytes.size, 8192)).any { bytes[it] == 0.toByte() }) throw IOException("geen tekst")
        try {
            return Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString().removePrefix("\uFEFF")
        } catch (_: CharacterCodingException) {
            // geen UTF-8
        }
        val opgegeven = if (html) TEKENSET.find(String(bytes, 0, minOf(bytes.size, 2048), Charsets.ISO_8859_1))?.groupValues?.get(1) else null
        val tekenset = opgegeven?.let { runCatching { Charset.forName(it) }.getOrNull() }?.takeIf { it != Charsets.UTF_8 }
        return String(bytes, tekenset ?: WINDOWS)
    }
}

internal fun InputStream.leesHoogstens(max: Int): ByteArray {
    val uit = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (uit.size() < max) {
        val n = read(buffer, 0, minOf(buffer.size, max - uit.size()))
        if (n < 0) break
        uit.write(buffer, 0, n)
    }
    return uit.toByteArray()
}

/** Een onderdeel uit een zip, of null als het er niet is. Uitgepakt te groot = fout (tegen "zipbommen"). */
internal fun ZipFile.onderdeel(pad: String): ByteArray? {
    val e = getEntry(pad) ?: return null
    val bytes = getInputStream(e).use { it.leesHoogstens(Bestandslezer.MAX_BYTES + 1) }
    if (bytes.size > Bestandslezer.MAX_BYTES) throw IOException("te groot")
    return bytes
}

/** Verzamelt tekst met opmaak en maakt er blokken van. */
internal class Schrijver {
    val blokken = mutableListOf<Blok>()
    private val lopend = mutableListOf<Loop>()

    val leeg get() = lopend.all { it.tekst.isBlank() }
    val eindigtOpWit get() = lopend.lastOrNull()?.tekst?.lastOrNull()?.isWhitespace() ?: true

    fun tekst(t: String, vet: Boolean = false, cursief: Boolean = false) {
        if (t.isEmpty()) return
        val vorige = lopend.lastOrNull()
        if (vorige != null && vorige.vet == vet && vorige.cursief == cursief && vorige.tekst.length < 4000) {
            lopend[lopend.lastIndex] = vorige.copy(tekst = vorige.tekst + t)
        } else lopend += Loop(t, vet, cursief)
    }

    fun tekst(t: List<Loop>) = t.forEach { tekst(it.tekst, it.vet, it.cursief) }

    fun neem(): List<Loop> = lopend.toList().also { lopend.clear() }

    fun alinea(kop: Int = 0, inspringen: Int = 0) {
        val t = neem()
        if (t.any { it.tekst.isNotBlank() }) blokken += Blok.Alinea(t, kop, inspringen)
    }

    /** Een tabel met één kolom is meestal een kader: gewone alinea's lezen dan prettiger. */
    fun tabel(rijen: List<List<Cel>>) {
        val gevuld = rijen.filter { r -> r.any { c -> c.tekst.any { it.tekst.isNotBlank() } } }
        if (gevuld.isEmpty()) return
        if (gevuld.all { it.size == 1 }) gevuld.forEach { blokken += Blok.Alinea(it[0].tekst) } else blokken += Blok.Tabel(gevuld)
    }

    fun nieuwePagina() {
        if (blokken.isNotEmpty() && blokken.last() != Blok.NieuwePagina) blokken += Blok.NieuwePagina
    }

    companion object {
        /** Blokken uit een tabelcel of noot als één tekst, met een regeleinde ertussen. */
        fun plat(blokken: List<Blok>): List<Loop> {
            val uit = mutableListOf<Loop>()
            fun voeg(t: List<Loop>) {
                if (uit.isNotEmpty()) uit += Loop("\n")
                uit += t
            }
            for (b in blokken) when (b) {
                is Blok.Alinea -> voeg(b.tekst)
                is Blok.Tabel -> b.rijen.forEach { r -> voeg(r.flatMapIndexed { i, c -> if (i == 0) c.tekst else listOf(Loop(" | ")) + c.tekst }) }
                else -> Unit
            }
            return uit
        }
    }
}
