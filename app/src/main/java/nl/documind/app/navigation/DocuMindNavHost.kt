package nl.documind.app.navigation

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.documind.app.DocuMindApp
import nl.documind.app.R
import nl.documind.app.ui.spel.PrestatiesScherm
import nl.documind.app.ui.chat.ChatLijstScherm
import nl.documind.app.ui.chat.ChatScherm
import nl.documind.app.ui.bibliotheek.BibliotheekScherm
import nl.documind.app.ui.documenten.DocumentenScherm
import nl.documind.app.ui.instellingen.InstellingenScherm
import nl.documind.app.ui.placeholder.PlaceholderScherm
import nl.documind.app.ui.start.StartScherm
import nl.documind.app.ui.viewer.ViewerScherm
import nl.documind.app.ui.zoeken.ZoekScherm

/**
 * De "kaart" van de app: welke route bij welk scherm hoort.
 * De NavController onthoudt de schermgeschiedenis, zodat "terug" werkt.
 */
@Composable
fun DocuMindNavHost(navController: NavHostController = rememberNavController()) {
    val terug: () -> Unit = { navController.navigateUp() }

    NavHost(navController = navController, startDestination = Start) {
        composable<Start> {
            val spel = (LocalContext.current.applicationContext as DocuMindApp).container.gamificatie
            val spelAan by spel.aan.collectAsStateWithLifecycle(initialValue = false)
            val stand by spel.stand.collectAsStateWithLifecycle(initialValue = null)
            StartScherm(
                onOpen = { route -> navController.navigate(route) { launchSingleTop = true } },
                spel = stand.takeIf { spelAan },
            )
        }
        composable<Prestaties> { PrestatiesScherm(onTerug = terug) }

        val zoeken: () -> Unit = { navController.navigate(Zoeken) { launchSingleTop = true } }
        composable<Documenten> {
            DocumentenScherm(onTerug = terug, onOpen = { id -> navController.navigate(Viewer(id)) }, onZoeken = zoeken)
        }
        composable<Viewer> { ViewerScherm(onTerug = terug, onVraagAi = { id -> navController.navigate(Chat(documentId = id)) }) }
        composable<Bibliotheek> {
            BibliotheekScherm(onTerug = terug, onOpen = { id -> navController.navigate(Viewer(id)) }, onZoeken = zoeken)
        }
        composable<Zoeken> {
            ZoekScherm(onTerug = terug, onOpen = { id, pagina, term -> navController.navigate(Viewer(id, pagina, term)) })
        }
        composable<Instellingen> { InstellingenScherm(onTerug = terug) }
        val naarInstellingen: () -> Unit = { navController.navigate(Instellingen) { launchSingleTop = true } }
        composable<AiChat> {
            ChatLijstScherm(onTerug = terug, onOpen = { id -> navController.navigate(Chat(id)) }, onInstellingen = naarInstellingen)
        }
        composable<Chat> {
            ChatScherm(onTerug = terug, onInstellingen = naarInstellingen, onBron = { id, pagina -> navController.navigate(Viewer(id, pagina)) })
        }

        // Lege schermen tot het onderdeel gebouwd wordt (getal = fase).
        placeholder<Samenvattingen>(R.string.samenvattingen, fase = 6, terug)
        placeholder<Mindmaps>(R.string.mindmaps, fase = 6, terug)
        placeholder<Flashcards>(R.string.flashcards, fase = 6, terug)
        placeholder<Quiz>(R.string.quiz, fase = 6, terug)
    }
}

// Hulpfunctie zodat elk placeholderscherm maar één regel kost.
private inline fun <reified T : Any> androidx.navigation.NavGraphBuilder.placeholder(
    @StringRes titel: Int,
    fase: Int,
    noinline onTerug: () -> Unit
) {
    composable<T> { PlaceholderScherm(titel = titel, fase = fase, onTerug = onTerug) }
}
