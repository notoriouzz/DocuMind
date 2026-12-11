package nl.documind.app

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import nl.documind.app.rag.StructuurBouwer
import nl.documind.app.work.TekstLeesWorker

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
        TekstLeesWorker.maakKanaal(this)
        achtergrond.launch {
            // Betere koppen-/stukkenherkenning in deze versie? Dan alle documenten opnieuw indelen.
            if (container.instellingenRepository.structuurVerouderd(StructuurBouwer.VERSIE)) {
                container.documentRepository.allesOpnieuwIndelen()
            }
            // Documenten die nog niet (helemaal) verwerkt zijn, verder verwerken
            TekstLeesWorker.start(this@DocuMindApp)
        }
    }

    /**
     * Android vraagt geheugen terug terwijl DocuMind op de achtergrond staat: het AI-model (± 2 GB) loslaten.
     * Bij de volgende vraag wordt het vanzelf weer geladen.
     */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_BACKGROUND) {
            (container.llmEngine as? nl.documind.app.ai.LiteRtLmEngine)?.geheugenNodig()
            container.zoekModel.geheugenNodig()
        }
    }

    /** Korte taken bij het starten van de app; leeft zo lang als de app. */
    private val achtergrond = CoroutineScope(SupervisorJob() + Dispatchers.IO)
}
