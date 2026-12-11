# Gebruikte open-source onderdelen

Alle onderdelen zijn gratis en werken offline. Geen Google Play-services, geen Firebase.

| Onderdeel | Waarvoor | Licentie | Bron |
|---|---|---|---|
| AndroidX (Compose, Room, DataStore, WorkManager, Navigation, Lifecycle, Core) | App-basis, database, achtergrondtaken | Apache-2.0 | https://developer.android.com/jetpack/androidx |
| Kotlin, kotlinx.serialization | Programmeertaal, routes | Apache-2.0 | https://kotlinlang.org |
| Tesseract4Android 4.8.0 (met Tesseract, Leptonica) | Tekstherkenning (OCR) | Apache-2.0 (Leptonica: BSD-2) | https://github.com/adaptech-cz/Tesseract4Android |
| tessdata_fast `nld.traineddata` | Nederlands taalbestand voor OCR | Apache-2.0 | https://github.com/tesseract-ocr/tessdata_fast |
| Material Icons (paden van pictogrammen) | Pictogrammen | Apache-2.0 | https://fonts.google.com/icons |
| LiteRT-LM | Lokaal taalmodel en zoekmodel | Apache-2.0 | https://github.com/google-ai-edge/LiteRT-LM |
| sherpa-onnx 1.13.8 (AAR, alleen arm64, in `app/libs`) | Ingebouwde voorleesstem | Apache-2.0 | https://github.com/k2-fsa/sherpa-onnx |
| ONNX Runtime (in de sherpa-onnx-AAR) | Rekenen voor de stem | MIT | https://github.com/microsoft/onnxruntime |
| espeak-ng (in de sherpa-onnx-AAR, + `espeak-ng-data`) | Uitspraak (tekst → klanken) | **GPL-3.0**: geaccepteerd zolang de app privé is (besluit Tartaruzz 11-12-2026); bij publiceren opnieuw bekijken | https://github.com/espeak-ng/espeak-ng |
| Piper-stem `nl_NL-alex-medium` (int8, niet in Git, `scripts\haal-stem.ps1`) | Nederlandse stem | dataset CC0 | https://github.com/OHF-Voice/voice-datasets |
| Modellen (door de gebruiker geïmporteerd, niet in de app): Gemma 4 E2B, EmbeddingGemma 2 Text 270M | AI-antwoorden, zoeken op betekenis | Apache-2.0 | https://huggingface.co/litert-community |
