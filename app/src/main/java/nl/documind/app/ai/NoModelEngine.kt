package nl.documind.app.ai

/**
 * Engine voor als er (nog) geen AI-model is geïmporteerd.
 * AI-knoppen tonen dan [redenNietBeschikbaar] in plaats van te werken.
 * Wordt in fase 5 aangevuld met een echte LiteRT-LM-engine.
 */
class NoModelEngine : LlmEngine {
    override val isBeschikbaar: Boolean = false

    override val redenNietBeschikbaar: String =
        "Er is nog geen AI-model geïmporteerd. Importeer een model via Instellingen."

    override suspend fun genereer(prompt: String): String =
        throw IllegalStateException(redenNietBeschikbaar)
}
