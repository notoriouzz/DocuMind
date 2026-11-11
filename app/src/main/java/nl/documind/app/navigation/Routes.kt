package nl.documind.app.navigation

import kotlinx.serialization.Serializable

// Elk scherm heeft een "route": het adres waarmee je ernaartoe navigeert.
// @Serializable laat Navigation Compose de route opslaan en herstellen
// (bijvoorbeeld na het draaien van het scherm).
// Later kunnen routes gegevens meekrijgen, zoals `data class Document(val id: Long)`.

@Serializable object Start
@Serializable object Documenten
@Serializable object AiChat
@Serializable object Mindmaps
@Serializable object Flashcards
@Serializable object Quiz
@Serializable object Samenvattingen
@Serializable object Bibliotheek
@Serializable object Instellingen

/**
 * PDF-viewer voor één document.
 * @param pagina openen op deze pagina (0-based); -1 = laatst gelezen pagina.
 * @param zoek zoekterm om meteen te markeren ("" = niet zoeken).
 */
@Serializable data class Viewer(val documentId: Long, val pagina: Int = -1, val zoek: String = "")

/** Zoeken in de tekst van alle documenten. */
@Serializable object Zoeken

/** XP, level, dagelijkse uitdagingen, badges en kleurenpaletten. */
@Serializable object Prestaties

/**
 * Eén AI-gesprek; [gesprekId] 0 = nieuw gesprek (wordt gemaakt bij de eerste vraag).
 * [documentId] ≠ 0: nieuw gesprek over dat ene document (vanuit de viewer).
 */
@Serializable data class Chat(val gesprekId: Long = 0, val documentId: Long = 0)
