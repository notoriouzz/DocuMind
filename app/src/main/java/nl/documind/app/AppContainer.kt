package nl.documind.app

import android.content.Context
import nl.documind.app.ai.LlmEngine
import nl.documind.app.ai.NoModelEngine
import nl.documind.app.data.DocumentRepository
import nl.documind.app.data.InstellingenRepository
import nl.documind.app.data.db.DocuMindDatabase

/**
 * Handmatige "dependency injection" (DI): hier worden de onderdelen van de app
 * één keer gemaakt en gedeeld. Schermen en ViewModels vragen wat ze nodig hebben
 * aan de container, in plaats van het zelf te maken.
 *
 * `by lazy` betekent: pas maken bij het eerste gebruik, zodat de app snel start.
 */
interface AppContainer {
    val llmEngine: LlmEngine
    val documentRepository: DocumentRepository
    val instellingenRepository: InstellingenRepository
}

class DefaultAppContainer(private val context: Context) : AppContainer {

    private val database: DocuMindDatabase by lazy { DocuMindDatabase.maak(context) }

    override val llmEngine: LlmEngine by lazy { NoModelEngine() }
    override val documentRepository: DocumentRepository by lazy { DocumentRepository(database) }
    override val instellingenRepository: InstellingenRepository by lazy { InstellingenRepository(context) }
}
