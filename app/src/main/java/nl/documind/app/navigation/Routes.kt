package nl.documind.app.navigation

import kotlinx.serialization.Serializable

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

/** Studeren → Samenvattingen: lijst met documenten, en de samenvatting van één document (6.1). */
@Serializable object Samenvattingen
@Serializable data class Samenvatting(val documentId: Long)

/** Zoeken in de tekst van alle documenten. */
@Serializable object Zoeken

/**
 * Eén AI-gesprek; [gesprekId] 0 = nieuw gesprek (wordt gemaakt bij de eerste vraag).
 * [documentId] ≠ 0: nieuw gesprek over dat ene document (vanuit de viewer).
 */
@Serializable data class Chat(val gesprekId: Long = 0, val documentId: Long = 0)
