package nl.documind.app.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import nl.documind.app.DocuMindApp
import nl.documind.app.VanBuiten
import nl.documind.app.ui.LocalBovenPil
import nl.documind.app.ui.PilBalk
import nl.documind.app.ui.PilItem
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import nl.documind.app.R
import nl.documind.app.ui.chat.ChatScherm
import nl.documind.app.ui.documenten.DocumentenScherm
import nl.documind.app.ui.instellingen.AiToevoegenScherm
import nl.documind.app.ui.instellingen.HandleidingScherm
import nl.documind.app.ui.instellingen.InstellingenScherm
import nl.documind.app.ui.instellingen.OnderdelenScherm
import nl.documind.app.ui.studeren.FlashcardsScherm
import nl.documind.app.ui.studeren.NieuweStudieScherm
import nl.documind.app.ui.studeren.OefenScherm
import nl.documind.app.ui.studeren.SamenvattingScherm
import nl.documind.app.ui.studeren.SamenvattingenScherm
import nl.documind.app.ui.studeren.QuizScherm
import nl.documind.app.ui.studeren.StapelScherm
import nl.documind.app.ui.studeren.StuderenScherm
import nl.documind.app.ui.viewer.ViewerScherm
import nl.documind.app.ui.instellingen.StemmenScherm
import nl.documind.app.ui.instellingen.UitspraakScherm
import nl.documind.app.ui.viewer.VoorleesMini
import nl.documind.app.ui.viewer.VoorleesMiniHoogte
import nl.documind.app.ui.viewer.VoorleesService
import nl.documind.app.ui.viewer.VoorleesStatus
import nl.documind.app.ui.zoeken.ZoekScherm
import nl.documind.app.work.Studiesoort

/** Eén knop in de pil onderin. */
private data class Tab(val route: Any, @param:StringRes val titel: Int, @param:DrawableRes val icoon: Int)

private val tabs = listOf(
    Tab(Documenten, R.string.documenten, R.drawable.ic_pil_documenten),
    Tab(Zoeken, R.string.zoeken_en_vragen, R.drawable.ic_pil_zoeken),
    Tab(Studeren, R.string.studeren, R.drawable.ic_pil_studeren),
    Tab(Instellingen, R.string.instellingen, R.drawable.ic_pil_instellingen),
)

/**
 * De "kaart" van de app: welke route bij welk scherm hoort.
 * De vier hoofdschermen staan in een zwevende pil onderin, met in het midden een plusknop
 * (document toevoegen). Andere schermen (viewer, gesprek) openen daaroverheen, zonder pil, met een terugpijl.
 */
@Composable
fun DocuMindNavHost(
    /** Document om te openen (getikt op de voorleesmelding); 0 = geen. */
    openDocument: Long = 0,
    onGeopend: () -> Unit = {},
    /** Uit een andere app gekregen: het Documentenscherm importeert het. */
    vanBuiten: VanBuiten? = null,
    onOntvangen: () -> Unit = {},
    navController: NavHostController = rememberNavController(),
) {
    val context = LocalContext.current
    val voorlezer = remember { (context.applicationContext as DocuMindApp).container.voorlezer }
    // Alleen wat de kleine balk toont: niet bij elk woord opnieuw tekenen
    val voorlezen by remember { voorlezer.status.map { it.copy(zin = "", zinNr = -1, woord = -1) }.distinctUntilChanged() }.collectAsStateWithLifecycle(VoorleesStatus())
    fun naarDocument(id: Long) {
        val open = navController.currentBackStackEntry?.takeIf { it.destination.hasRoute<Viewer>() }?.toRoute<Viewer>()
        if (open?.documentId != id) navController.navigate(Viewer(id))
    }
    val terug: () -> Unit = { navController.navigateUp() }
    val huidig by navController.currentBackStackEntryAsState()
    val bestemming = huidig?.destination
    val opTab = tabs.any { t -> bestemming?.hierarchy?.any { it.hasRoute(t.route::class) } == true }

    // Wisselen van tabblad: geen stapel van tabbladen opbouwen; elk tabblad onthoudt waar je was.
    fun naarTab(route: Any) = navController.navigate(route) {
        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
    val naarAiToevoegen: () -> Unit = { navController.navigate(AiToevoegen) { launchSingleTop = true } }
    // Plus: het Documentenscherm vraagt wat je wilt toevoegen en zet dit terug op false
    var importVraag by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(openDocument) { if (openDocument != 0L) { naarDocument(openDocument); onGeopend() } }
    // Niet via naarTab: dat zet een open document weer terug, en dan ziet het Documentenscherm de import niet
    LaunchedEffect(vanBuiten) { if (vanBuiten != null) navController.popBackStack<Documenten>(inclusive = false) }
    val metMini = opTab && voorlezen.bezig

    CompositionLocalProvider(LocalBovenPil provides if (metMini) VoorleesMiniHoogte + 8.dp else 0.dp) { Box(Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = Documenten,
            modifier = Modifier.fillMaxSize(),
        ) {
            composable<Documenten> {
                DocumentenScherm(
                    onOpen = { id -> navController.navigate(Viewer(id)) },
                    importVraag = importVraag, onImportGestart = { importVraag = false },
                    vanBuiten = vanBuiten, onOntvangen = onOntvangen,
                )
            }
            composable<Zoeken> {
                ZoekScherm(
                    onOpen = { id, pagina, term -> navController.navigate(Viewer(id, pagina, term)) },
                    onVraag = { vraag -> navController.navigate(Chat(vraag = vraag)) }, onGesprek = { id -> navController.navigate(Chat(id)) },
                    onAiToevoegen = naarAiToevoegen,
                )
            }
            composable<Studeren> { 
                StuderenScherm(
                    onSamenvattingen = { navController.navigate(Samenvattingen()) { launchSingleTop = true } },
                    onStapels = { navController.navigate(Flashcards()) { launchSingleTop = true } },
                    onOefenen = { navController.navigate(Oefenen()) { launchSingleTop = true } },
                )
            }
            composable<Samenvattingen> {
                SamenvattingenScherm(
                    onTerug = terug, onOpen = { id -> navController.navigate(Samenvatting(id)) },
                    onNieuw = { documentId -> navController.navigate(NieuweStudie(Studiesoort.SAMENVATTING, documentId)) { launchSingleTop = true } },
                )
            }
            composable<NieuweStudie> { plek ->
                val soort = plek.toRoute<NieuweStudie>().soort
                NieuweStudieScherm(
                    onTerug = terug, onAiToevoegen = naarAiToevoegen, onEerdere = { id -> navController.navigate(Samenvattingen(id)) { launchSingleTop = true } },
                    // Terug vanaf het resultaat gaat naar de lijst of het document, niet naar het keuzescherm
                    onGemaakt = { id -> navController.navigate(if (soort == Studiesoort.FLASHCARDS) Stapel(id) else Samenvatting(id)) { popUpTo<NieuweStudie> { inclusive = true } } },
                )
            }
            composable<Samenvatting> {
                SamenvattingScherm(
                    onTerug = terug, onPagina = { id, pagina -> navController.navigate(Viewer(id, pagina)) },
                    onVraag = { id -> navController.navigate(Chat(samenvattingId = id)) { launchSingleTop = true } },
                )
            }

            composable<Flashcards> {
                FlashcardsScherm(
                    onTerug = terug, onOpen = { id -> navController.navigate(Stapel(id)) { launchSingleTop = true } },
                    onOefenen = { navController.navigate(Oefenen()) { launchSingleTop = true } },
                    onNieuw = { documentId -> navController.navigate(NieuweStudie(Studiesoort.FLASHCARDS, documentId)) { launchSingleTop = true } },
                )
            }
            composable<Stapel> {
                StapelScherm(
                    onTerug = terug, onOefenen = { id -> navController.navigate(Oefenen(id)) { launchSingleTop = true } },
                    onQuiz = { id -> navController.navigate(Quiz(id)) { launchSingleTop = true } },
                    onPagina = { id, pagina -> navController.navigate(Viewer(id, pagina)) },
                )
            }
            composable<Quiz> { QuizScherm(onTerug = terug, onPagina = { id, pagina -> navController.navigate(Viewer(id, pagina)) }) }
            composable<Oefenen> { OefenScherm(onTerug = terug, onPagina = { id, pagina -> navController.navigate(Viewer(id, pagina)) }) }

            composable<Viewer> {
                ViewerScherm(
                    onTerug = terug, onVraagAi = { id -> navController.navigate(Chat(documentId = id)) },
                    onVraagPagina = { id, pagina -> navController.navigate(Chat(documentId = id, pagina = pagina)) },
                    onSamenvatting = { id -> navController.navigate(NieuweStudie(Studiesoort.SAMENVATTING, id, meteen = true)) { launchSingleTop = true } }, onFlashcards = { id -> navController.navigate(Flashcards(id)) },
                )
            }
            composable<Instellingen> {
                InstellingenScherm(
                    onHandleiding = { navController.navigate(Handleiding) { launchSingleTop = true } },
                    onOnderdelen = { navController.navigate(Onderdelen) { launchSingleTop = true } },
                    onStemmen = { navController.navigate(Stemmen) { launchSingleTop = true } },
                    onUitspraak = { navController.navigate(Uitspraaklijst) { launchSingleTop = true } },
                    onAiToevoegen = naarAiToevoegen,
                )
            }
            composable<AiToevoegen> { AiToevoegenScherm(onTerug = terug) }
            composable<Handleiding> { HandleidingScherm(onTerug = terug) }
            composable<Stemmen> { StemmenScherm(onTerug = terug) }
            composable<Uitspraaklijst> { UitspraakScherm(onTerug = terug) }
            composable<Onderdelen> { OnderdelenScherm(onTerug = terug) }
            composable<Chat> {
                ChatScherm(onTerug = terug, onAiToevoegen = naarAiToevoegen, onBron = { id, pagina -> navController.navigate(Viewer(id, pagina)) })
            }
        }

        if (metMini) VoorleesMini(
            voorlezen,
            onOpen = { voorlezen.los?.let { navController.navigate(it.route) { launchSingleTop = true } } ?: naarDocument(voorlezen.documentId) },
            onAfspelen = { voorlezer.hervat(); VoorleesService.start(context) }, onPauze = voorlezer::pauzeer, onStop = voorlezer::stop,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 84.dp),
        )
        if (opTab) PilBalk(
            items = tabs.map { t ->
                PilItem(t.icoon, stringResource(t.titel), bestemming?.hierarchy?.any { it.hasRoute(t.route::class) } == true) { naarTab(t.route) }
            },
            plusNaam = stringResource(R.string.pdf_importeren),
            onPlus = {
                navController.popBackStack<Documenten>(inclusive = false)
                importVraag = true
            },
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
        )
    } }
}
