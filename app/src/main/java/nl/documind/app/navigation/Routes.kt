package nl.documind.app.navigation

import kotlinx.serialization.Serializable
import nl.documind.app.work.Studiesoort

// Elk scherm heeft een "route": het adres waarmee je ernaartoe navigeert.
// @Serializable laat Navigation Compose de route opslaan en herstellen
// (bijvoorbeeld na het draaien van het scherm).
// Later kunnen routes gegevens meekrijgen, zoals `data class Document(val id: Long)`.

// Hoofdschermen (tabbladen in de balk onderin)
@Serializable object Documenten
@Serializable object Studeren

@Serializable object Instellingen

/** Vanuit Instellingen: uitleg per onderdeel, de gebruikte bibliotheken met hun licentie, eigen uitspraak en de stemmen voor het voorlezen. */
@Serializable object Handleiding
@Serializable object Onderdelen
@Serializable data object Uitspraaklijst
@Serializable data object Stemmen

/**
 * PDF-viewer voor één document.
 * @param pagina openen op deze pagina (0-based); -1 = laatst gelezen pagina.
 * @param zoek zoekterm om meteen te markeren ("" = niet zoeken).
 */
@Serializable data class Viewer(val documentId: Long, val pagina: Int = -1, val zoek: String = "")

/** Studeren → Samenvattingen: de lijst (van één document, of 0 = alle), en er één lezen (6.1). */
@Serializable data class Samenvattingen(val documentId: Long = 0)
@Serializable data class Samenvatting(val id: Long)

/** Studeren → Oefenen: de stapels (van alle documenten of van één), één stapel, en oefenen ([Oefenen.stapelId] 0 = uit alle stapels) (6.2). */
@Serializable data class Flashcards(val documentId: Long = 0)
@Serializable data class Stapel(val id: Long)
@Serializable data class Oefenen(val stapelId: Long = 0)

/** Meerkeuzequiz over één stapel (6.3). */
@Serializable data class Quiz(val stapelId: Long)


/** Hoofdstukken of pagina's kiezen voor een nieuwe samenvatting of stapel flashcards. [meteen] = een kort document zonder te kiezen helemaal samenvatten. */
@Serializable data class NieuweStudie(val soort: Studiesoort, val documentId: Long = 0, val meteen: Boolean = false)

/** Zoeken in alle documenten, vragen aan de AI, en de lijst met gesprekken. */
@Serializable object Zoeken

/**
 * Eén AI-gesprek; [gesprekId] 0 = nieuw gesprek (wordt gemaakt bij de eerste vraag).
 * [vraag] = meteen stellen (vanuit het zoekveld).
 * [documentId] ≠ 0: nieuw gesprek over dat ene document (vanuit de viewer); [pagina] ≥ 0: alleen over die pagina.
 * [samenvattingId] ≠ 0: verder praten over het document van die samenvatting, met de samenvatting erbij.
 */
@Serializable data class Chat(val gesprekId: Long = 0, val documentId: Long = 0, val pagina: Int = -1, val vraag: String = "", val samenvattingId: Long = 0)

/** De AI-bestanden downloaden en in de app zetten. */
@Serializable
data object AiToevoegen
