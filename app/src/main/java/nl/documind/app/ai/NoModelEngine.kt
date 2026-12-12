package nl.documind.app.ai

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow

/**
 * Engine zonder model: AI-knoppen tonen dan [redenNietBeschikbaar] in plaats van te werken.
 * Gebruikt in tests en als vangnet.
 */
class NoModelEngine : LlmEngine {
    override val toestand: StateFlow<ModelToestand> = MutableStateFlow(ModelToestand(ModelStand.GEEN_MODEL))

    override val redenNietBeschikbaar: String =
        "Er is nog geen AI-model geïmporteerd. Importeer een model via Instellingen."

    override suspend fun laad(): Boolean = false
    override suspend fun ontlaad() = Unit
    override fun antwoord(vraag: String, systeem: String?, eerder: List<ChatBericht>, temperatuur: Double, patroon: String?, beeld: ByteArray?, geluid: ByteArray?): Flow<String> =
        flow { throw IllegalStateException(redenNietBeschikbaar) }
    override suspend fun modelGewijzigd() = Unit
}
