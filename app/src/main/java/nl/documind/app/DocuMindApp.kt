package nl.documind.app

import android.app.Application

/**
 * Start als eerste wanneer de app opent (nog vóór MainActivity) en blijft bestaan
 * zolang de app draait. Daarom staat de [AppContainer] hier.
 *
 * Gebruik in een Activity: `(application as DocuMindApp).container`.
 */
class DocuMindApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = DefaultAppContainer(applicationContext)
    }
}
