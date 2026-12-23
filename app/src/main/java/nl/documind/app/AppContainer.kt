package nl.documind.app

import android.content.Context
import nl.documind.app.ai.LlmEngine
import nl.documind.app.data.DocumentImporter
import nl.documind.app.data.DocumentOpslag
import nl.documind.app.data.DocumentRepository
import nl.documind.app.data.DocumentVerwerker
import nl.documind.app.data.ZoekRepository
import nl.documind.app.data.NotitieRepository
import nl.documind.app.data.InstellingenRepository
import nl.documind.app.data.db.DocuMindDatabase
import nl.documind.app.pdf.Miniaturen

/**
 * Handmatige "dependency injection" (DI): hier worden de onderdelen van de app
 * één keer gemaakt en gedeeld. Schermen en ViewModels vragen wat ze nodig hebben
 * aan de container, in plaats van het zelf te maken.
 *
 * `by lazy` betekent: pas maken bij het eerste gebruik, zodat de app snel start.
 */
interface AppContainer {
    val llmEngine: LlmEngine
    val modelOpslag: nl.documind.app.ai.ModelOpslag
    val documentRepository: DocumentRepository
    val documentImporter: DocumentImporter
    val instellingenRepository: InstellingenRepository
    val miniaturen: Miniaturen
    val documentVerwerker: DocumentVerwerker
    val zoekRepository: ZoekRepository
    val notitieRepository: NotitieRepository
    val chatRepository: nl.documind.app.data.ChatRepository
    val ophaler: nl.documind.app.rag.Ophaler
    val zoekModel: nl.documind.app.ai.ZoekModel
    val vectorDao: nl.documind.app.data.db.VectorDao
    val samenvatter: nl.documind.app.study.Samenvatter
    val kaartjes: nl.documind.app.study.Kaartjes
    val kleurtags: nl.documind.app.study.Kleurtags
    val voorlezer: nl.documind.app.ui.viewer.Voorlezer
}

class DefaultAppContainer(private val context: Context) : AppContainer {

    private val database: DocuMindDatabase by lazy { DocuMindDatabase.maak(context) }
    private val opslag: DocumentOpslag by lazy {
        DocumentOpslag(context.filesDir, DocumentOpslag.androidRuimteMeter(context, context.filesDir))
    }

    override val modelOpslag: nl.documind.app.ai.ModelOpslag by lazy { nl.documind.app.ai.ModelOpslag(context) }
    override val llmEngine: LlmEngine by lazy { nl.documind.app.ai.LiteRtLmEngine(context, modelOpslag) }
    override val documentRepository: DocumentRepository by lazy { DocumentRepository(database, opslag) }
    override val documentImporter: DocumentImporter by lazy { DocumentImporter(context, database.documentDao(), opslag) }
    override val instellingenRepository: InstellingenRepository by lazy { InstellingenRepository(context) }
    override val miniaturen: Miniaturen by lazy { Miniaturen(java.io.File(context.cacheDir, "miniaturen")) }
    override val documentVerwerker: DocumentVerwerker by lazy { DocumentVerwerker(database, opslag) }
    override val zoekRepository: ZoekRepository by lazy { ZoekRepository(database) }
    override val notitieRepository: NotitieRepository by lazy { NotitieRepository(database) }
    override val chatRepository: nl.documind.app.data.ChatRepository by lazy { nl.documind.app.data.ChatRepository(database) }
    override val ophaler: nl.documind.app.rag.Ophaler by lazy { nl.documind.app.rag.Ophaler(database, zoekModel) }
    override val zoekModel: nl.documind.app.ai.ZoekModel by lazy {
        nl.documind.app.ai.ZoekModel(context, nl.documind.app.ai.ModelOpslag(context, nl.documind.app.ai.ZoekModel.NAAM))
    }
    override val vectorDao: nl.documind.app.data.db.VectorDao by lazy { database.vectorDao() }
    override val samenvatter: nl.documind.app.study.Samenvatter by lazy { nl.documind.app.study.Samenvatter(database, llmEngine) }
    override val kaartjes: nl.documind.app.study.Kaartjes by lazy { nl.documind.app.study.Kaartjes(database, samenvatter) }
    override val kleurtags: nl.documind.app.study.Kleurtags by lazy { nl.documind.app.study.Kleurtags(samenvatter, notitieRepository, llmEngine) }
    override val voorlezer: nl.documind.app.ui.viewer.Voorlezer by lazy { nl.documind.app.ui.viewer.Voorlezer(context, documentRepository) }
}
