package nl.documind.app.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import nl.documind.app.R
import nl.documind.app.ui.chat.ChatLijstScherm
import nl.documind.app.ui.chat.ChatScherm
import nl.documind.app.ui.documenten.DocumentenScherm
import nl.documind.app.ui.instellingen.InstellingenScherm
import nl.documind.app.ui.studeren.StuderenScherm
import nl.documind.app.ui.viewer.ViewerScherm
import nl.documind.app.ui.zoeken.ZoekScherm

/** Eén knop in de balk onderin. */
private data class Tab(val route: Any, @param:StringRes val titel: Int, @param:DrawableRes val icoon: Int)

private val tabs = listOf(
    Tab(Documenten, R.string.documenten, R.drawable.ic_onderdeel_documenten),
    Tab(Zoeken, R.string.zoeken, R.drawable.ic_zoeken),
    Tab(AiChat, R.string.ai, R.drawable.ic_onderdeel_chat),
    Tab(Studeren, R.string.studeren, R.drawable.ic_onderdeel_flashcards),
)

/**
 * De "kaart" van de app: welke route bij welk scherm hoort.
 * De vier hoofdschermen staan in een balk onderin; andere schermen (viewer, gesprek, instellingen)
 * openen daaroverheen, zonder balk, met een terugpijl.
 */
@Composable
fun DocuMindNavHost(navController: NavHostController = rememberNavController()) {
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
    val naarInstellingen: () -> Unit = { navController.navigate(Instellingen) { launchSingleTop = true } }

    Scaffold(
        // Systeembalken laten we over aan de schermen zelf; deze Scaffold houdt alleen ruimte vrij voor de balk onderin.
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            if (opTab) NavigationBar {
                tabs.forEach { t ->
                    NavigationBarItem(
                        selected = bestemming?.hierarchy?.any { it.hasRoute(t.route::class) } == true,
                        onClick = { naarTab(t.route) },
                        icon = { Icon(painterResource(t.icoon), contentDescription = null) },
                        label = { Text(stringResource(t.titel)) },
                    )
                }
            }
        }
    ) { binnen ->
        NavHost(
            navController = navController,
            startDestination = Documenten,
            // consumeWindowInsets: de schermen weten dan dat de balk onderin de navigatiebalk al afdekt (geen dubbele ruimte).
            modifier = Modifier.padding(binnen).consumeWindowInsets(binnen),
        ) {
            composable<Documenten> {
                DocumentenScherm(onOpen = { id -> navController.navigate(Viewer(id)) }, onInstellingen = naarInstellingen)
            }
            composable<Zoeken> {
                ZoekScherm(onOpen = { id, pagina, term -> navController.navigate(Viewer(id, pagina, term)) }, onInstellingen = naarInstellingen)
            }
            composable<AiChat> {
                ChatLijstScherm(onOpen = { id -> navController.navigate(Chat(id)) }, onInstellingen = naarInstellingen)
            }
            composable<Studeren> { StuderenScherm(onInstellingen = naarInstellingen) }

            composable<Viewer> { ViewerScherm(onTerug = terug, onVraagAi = { id -> navController.navigate(Chat(documentId = id)) }) }
            composable<Instellingen> { InstellingenScherm(onTerug = terug) }
            composable<Chat> {
                ChatScherm(onTerug = terug, onInstellingen = naarInstellingen, onBron = { id, pagina -> navController.navigate(Viewer(id, pagina)) })
            }
        }
    }
}
