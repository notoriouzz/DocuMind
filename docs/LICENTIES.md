# Gebruikte open-source onderdelen

DocuMind zelf valt onder de **GPL-3.0** (zie `LICENSE`). Alle onderdelen hieronder zijn gratis, werken offline en passen bij de GPL-3.0. Geen Google Play-services, geen Firebase. Dezelfde lijst, met de volledige licentieteksten (`app/src/main/assets/licenties/`), staat in de app onder Instellingen → Open-source onderdelen (`OnderdelenScherm.kt`).

| Onderdeel | Waarvoor | Licentie | Bron |
|---|---|---|---|
| AndroidX (Compose, Room, DataStore, WorkManager, Navigation, Lifecycle, Core) | App-basis, database, achtergrondtaken | Apache-2.0 | https://developer.android.com/jetpack/androidx |
| Kotlin, kotlinx.serialization, coroutines | Programmeertaal, routes | Apache-2.0 | https://kotlinlang.org |
| Tesseract4Android 4.8.0 (met Tesseract) | Tekstherkenning (OCR) | Apache-2.0 | https://github.com/adaptech-cz/Tesseract4Android |
| Leptonica (in Tesseract4Android) | Beeldbewerking voor OCR | BSD-2 | https://github.com/DanBloomberg/leptonica |
| libjpeg (in Tesseract4Android) | JPEG lezen voor OCR | IJG ("this software is based in part on the work of the Independent JPEG Group") | https://ijg.org |
| libpng (in Tesseract4Android) | PNG lezen voor OCR | PNG Reference Library License 2 | http://www.libpng.org/pub/png/libpng.html |
| tessdata_fast `nld`, `eng`, `deu`, `fra`, `spa` (`.traineddata`) | Taalbestanden voor OCR | Apache-2.0 | https://github.com/tesseract-ocr/tessdata_fast |
| Material Icons (paden van pictogrammen) | Pictogrammen | Apache-2.0 | https://fonts.google.com/icons |
| LiteRT-LM | Lokaal taalmodel en zoekmodel | Apache-2.0 | https://github.com/google-ai-edge/LiteRT-LM |
| sherpa-onnx 1.13.8 (AAR, alleen arm64, in `app/libs`) | Ingebouwde voorleesstem | Apache-2.0 | https://github.com/k2-fsa/sherpa-onnx |
| ONNX Runtime (in de sherpa-onnx-AAR) | Rekenen voor de stem | MIT | https://github.com/microsoft/onnxruntime |
| espeak-ng (in de sherpa-onnx-AAR, + `espeak-ng-data`) | Uitspraak (tekst → klanken) | **GPL-3.0**: daarom staat DocuMind zelf onder de GPL-3.0 (besluit Tartaruzz 12-12-2026) | https://github.com/espeak-ng/espeak-ng |
| Piper-stem `nl_NL-alex-medium` (int8, niet in Git, `scripts\haal-stem.ps1`) | Nederlandse stem | dataset CC0 | https://github.com/OHF-Voice/voice-datasets |
| Piper-stem `en_US-kristin-medium` (int8, niet in Git, `scripts\haal-stem.ps1`) | Engelse stem | publiek domein (opnames van LibriVox, stem van Bryce Beattie) | https://huggingface.co/rhasspy/piper-voices |
| Modellen (door de gebruiker geïmporteerd, niet in de app): Gemma 4 E2B, EmbeddingGemma 2 Text 270M | AI-antwoorden, zoeken op betekenis | Apache-2.0 | https://huggingface.co/litert-community |
