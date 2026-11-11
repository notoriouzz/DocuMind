package nl.documind.app.data

import nl.documind.app.data.db.DocumentEntity
import nl.documind.app.data.db.TagEntity
import java.text.Normalizer

/** Een document met alles wat de lijst ervan laat zien: mapnaam en tags. */
data class DocumentWeergave(
    val document: DocumentEntity,
    val mapNaam: String?,
    val tags: List<TagEntity>,
)

/** Hulpfuncties voor zoeken op titel. */
object Zoeken {
    private val tekens = Regex("\\p{M}+") // accenttekens na het "uit elkaar halen" van letters

    /** "Ärztegesetz" → "arztegesetz": kleine letters, zonder accenten, overbodige spaties weg. */
    fun normaliseer(tekst: String): String =
        Normalizer.normalize(tekst, Normalizer.Form.NFD).replace(tekens, "").lowercase().trim().replace(Regex("\\s+"), " ")

    /** Komen alle woorden van de zoekterm voor in de titel (in willekeurige volgorde)? */
    fun past(titel: String, zoekterm: String): Boolean {
        val woorden = normaliseer(zoekterm).split(' ').filter { it.isNotEmpty() }
        if (woorden.isEmpty()) return true
        val t = normaliseer(titel)
        return woorden.all { it in t }
    }
}
