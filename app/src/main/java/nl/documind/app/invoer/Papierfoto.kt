package nl.documind.app.invoer

import java.io.Serializable
import kotlin.math.abs

/** Eén gemaakte foto (adres als tekst) en het deel dat je ervan wilt houden. Serializable: Android kan de app sluiten terwijl de camera open is. */
data class Papierfoto(val uri: String, val snede: Uitsnede = Uitsnede()) : Serializable

/** Het deel van een foto dat blijft; de randen lopen van 0 (links/boven) tot 1 (rechts/onder). */
data class Uitsnede(val links: Float = 0f, val boven: Float = 0f, val rechts: Float = 1f, val onder: Float = 1f) : Serializable {

    /** Welke randen een vinger vasthoudt; alle vier = het hele kader verschuiven. */
    data class Greep(val links: Boolean, val boven: Boolean, val rechts: Boolean, val onder: Boolean) {
        val alles get() = links && boven && rechts && onder
    }

    /** @return wat je op ([x], [y]) vastpakt, of null als je naast het kader zit. [margeX]/[margeY] = hoe ver je ernaast mag zitten. */
    fun pak(x: Float, y: Float, margeX: Float, margeY: Float): Greep? {
        if (x < links - margeX || x > rechts + margeX || y < boven - margeY || y > onder + margeY) return null
        val bijLinks = x - links < rechts - x
        val bijBoven = y - boven < onder - y
        val g = Greep(
            links = bijLinks && abs(x - links) <= margeX, boven = bijBoven && abs(y - boven) <= margeY,
            rechts = !bijLinks && abs(x - rechts) <= margeX, onder = !bijBoven && abs(y - onder) <= margeY,
        )
        return if (g.links || g.boven || g.rechts || g.onder) g else Greep(true, true, true, true)
    }

    fun sleep(g: Greep, dx: Float, dy: Float): Uitsnede {
        if (g.alles) {
            val x = dx.coerceIn(-links, maxOf(-links, 1 - rechts))
            val y = dy.coerceIn(-boven, maxOf(-boven, 1 - onder))
            return Uitsnede(links + x, boven + y, rechts + x, onder + y)
        }
        return Uitsnede(
            links = if (g.links) (links + dx).coerceIn(0f, maxOf(0f, rechts - KLEINST)) else links,
            boven = if (g.boven) (boven + dy).coerceIn(0f, maxOf(0f, onder - KLEINST)) else boven,
            rechts = if (g.rechts) (rechts + dx).coerceIn(minOf(1f, links + KLEINST), 1f) else rechts,
            onder = if (g.onder) (onder + dy).coerceIn(minOf(1f, boven + KLEINST), 1f) else onder,
        )
    }

    private companion object {
        /** Kleinste kader: een tiende van de foto. */
        const val KLEINST = 0.1f
    }
}
