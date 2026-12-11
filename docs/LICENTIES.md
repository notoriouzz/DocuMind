# Gebruikte open-source onderdelen

DocuMind zelf valt onder de **GPL-3.0** (zie `LICENSE`). Alle onderdelen hieronder zijn gratis, werken offline en passen bij de GPL-3.0. Geen Google Play-services, geen Firebase. Dezelfde lijst staat in de app onder Instellingen → Gebruikte onderdelen en licenties.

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
| espeak-ng (in de sherpa-onnx-AAR, + `espeak-ng-data`) | Uitspraak (tekst → klanken) | **GPL-3.0**: daarom staat DocuMind zelf onder de GPL-3.0 (besluit Tartaruzz 12-12-2026) | https://github.com/espeak-ng/espeak-ng |
| Piper-stem `nl_NL-alex-medium` (int8, niet in Git, `scripts\haal-stem.ps1`) | Nederlandse stem | dataset CC0 | https://github.com/OHF-Voice/voice-datasets |
| Modellen (door de gebruiker geïmporteerd, niet in de app): Gemma 4 E2B, EmbeddingGemma 2 Text 270M | AI-antwoorden, zoeken op betekenis | Apache-2.0 | https://huggingface.co/litert-community |
