package nl.documind.app.navigation

import kotlinx.serialization.Serializable
import nl.documind.app.work.Studiesoort

// Elk scherm heeft een "route": het adres waarmee je ernaartoe navigeert.
// @Serializable laat Navigation Compose de route opslaan en herstellen
// (bijvoorbeeld na het draaien van het scherm).
// Later kunnen routes gegevens meekrijgen, zoals `data class Document(val id: Long)`.

// Hoofdschermen (tabbladen in de balk onderin)
@Serializable object Documenten
@Serializable object AiChat
@Serializable object Studeren

@Serializable object Instellingen

/** Vanuit Instellingen: uitleg per onderdeel, en de gebruikte bibliotheken met hun licentie. */
@Serializable object Handleiding
@Serializable object Onderdelen

/**
 * PDF-viewer voor één document.
 * @param pagina openen op deze pagina (0-based); -1 = laatst gelezen pagina.
 * @param zoek zoekterm om meteen te markeren ("" = niet zoeken).
 */
@Serializable data class Viewer(val documentId: Long, val pagina: Int = -1, val zoek: String = "")

/** Studeren → Samenvattingen: de lijst (van één document, of 0 = alle), en er één lezen (6.1). */
@Serializable data class Samenvattingen(val documentId: Long = 0)
@Serializable data class Samenvatting(val id: Long)

/** Studeren → Flashcards (of met [Flashcards.quiz]: Quiz): de stapels, één stapel, en oefenen ([Oefenen.stapelId] 0 = uit alle stapels) (6.2). */
@Serializable data class Flashcards(val documentId: Long = 0, val quiz: Boolean = false)
@Serializable data class Stapel(val id: Long)
@Serializable data class Oefenen(val stapelId: Long = 0)

/** Meerkeuzequiz over één stapel (6.3). */
@Serializable data class Quiz(val stapelId: Long)

/** Studeren → Mindmaps: een document kiezen, en de mindmap van zijn koppen (6.4). */
@Serializable object Mindmaps
@Serializable data class Mindmap(val documentId: Long)

/** Hoofdstukken of pagina's kiezen voor een nieuwe samenvatting of stapel flashcards. */
@Serializable data class NieuweStudie(val soort: Studiesoort, val documentId: Long = 0)

/** Zoeken in de tekst van alle documenten. */
@Serializable object Zoeken

/**
 * Eén AI-gesprek; [gesprekId] 0 = nieuw gesprek (wordt gemaakt bij de eerste vraag).
 * [documentId] ≠ 0: nieuw gesprek over dat ene document (vanuit de viewer); [pagina] ≥ 0: alleen over die pagina.
 */
@Serializable data class Chat(val gesprekId: Long = 0, val documentId: Long = 0, val pagina: Int = -1)
