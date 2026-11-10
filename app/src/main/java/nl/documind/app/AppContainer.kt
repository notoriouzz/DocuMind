package nl.documind.app

import android.content.Context
import nl.documind.app.ai.LlmEngine
import nl.documind.app.ai.NoModelEngine

/**
 * Handmatige "dependency injection" (DI): hier worden de onderdelen van de app
 * één keer gemaakt en gedeeld. Schermen en ViewModels vragen wat ze nodig hebben
 * aan de container, in plaats van het zelf te maken.
 *
 * Komt er later iets bij (database, repositories, PDF-verwerking), dan voegen we
 * het hier toe als `val ... by lazy { ... }`. `lazy` betekent: pas maken bij het
 * eerste gebruik, zodat de app snel start.
 */
interface AppContainer {
    val llmEngine: LlmEngine
}

class DefaultAppContainer(
    @Suppress("unused") private val context: Context
) : AppContainer {
    override val llmEngine: LlmEngine by lazy { NoModelEngine() }
}
