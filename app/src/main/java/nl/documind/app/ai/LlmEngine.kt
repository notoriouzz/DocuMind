package nl.documind.app.ai

/**
 * Gemeenschappelijke ingang voor een taalmodel.
 *
 * De rest van de app praat alleen met deze interface, nooit direct met LiteRT-LM.
 * Zo kan de app ook zonder model werken ([NoModelEngine]) en kunnen we later
 * een ander model of een andere engine kiezen zonder de schermen aan te passen.
 */
interface LlmEngine {
    /** `true` als er een model geladen is en de AI-functies te gebruiken zijn. */
    val isBeschikbaar: Boolean

    /** Korte uitleg voor de gebruiker als [isBeschikbaar] `false` is. */
    val redenNietBeschikbaar: String?

    /** Laat het model een antwoord schrijven op [prompt]. */
    suspend fun genereer(prompt: String): String
}
