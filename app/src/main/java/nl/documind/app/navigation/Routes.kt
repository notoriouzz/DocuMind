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

/** PDF-viewer voor één document. */
@Serializable data class Viewer(val documentId: Long)
