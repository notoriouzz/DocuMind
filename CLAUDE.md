# CLAUDE.md – DocuMind

Dit bestand wordt bij elke start automatisch gelezen. Houd het kort.

## Wie en wat
- Gebruiker: Tartaruzz, **absolute beginner** (geen ervaring met Kotlin, Gradle, Git). Communiceer in het **Nederlands**, kort en concreet.
- Project: DocuMind, offline Android-app voor documentanalyse en studiemateriaal (zie `docs/ANALYSE.md`).
- Lees bij de start van elke sessie `PROJECT_STATUS.md`. Werk het bij na elke afgeronde stap en geef na elke fase een korte status.

## Omgeving
- Windows 11, PowerShell 7 (`pwsh`) en 5.1, Android Studio 2026.2.2, `JAVA_HOME` = Studio-JBR (JDK 25), `ANDROID_HOME` = `%LOCALAPPDATA%\Android\Sdk`.
- Testtoestel: Galaxy S22+ (SM-S906B, Exynos 2200, 8 GB), sinds 12-2026 LineageOS 24.0 = Android 17 (API 37), via USB-ADB (`adb` staat in PATH). App bedienen via adb: `. .\scripts\ui-hulp.ps1`.
- Git + `gh` ingesteld en ingelogd (account `notoriouzz`, noreply-e-mail).

## Vaste technische keuzes (niet wijzigen zonder overleg)
- Kotlin, Jetpack Compose (Material 3), MVVM, één app-module met pakketscheiding (`ui`, `navigation`, `data`, `pdf`, `ocr`, `ai`, `rag`, `study`, `work`), handmatige DI via `AppContainer`.
- `minSdk 36`; compile/target zoals het project aangemaakt is. Package `nl.documind.app`.
- Room (+FTS4), DataStore, WorkManager, Navigation Compose, kotlinx.serialization.
- PDF: ingebouwde `PdfRenderer` (API 35+). OCR: **Tesseract4Android** (Apache-2.0, via JitPack) met Nederlands taalbestand in de app (besluit Tartaruzz 11-11-2026; ML Kit afgewezen vanwege Play-services/Firebase-hulpbibliotheken).
- AI: LiteRT-LM + Gemma 4 E2B; model wordt door de gebruiker geïmporteerd, nooit in de APK of Git.
- **Verboden:** Google Play-services, Firebase, betaalde API's, verplichte accounts of cloud. Elke nieuwe bibliotheek eerst voorleggen (licentie, onderhoud, geschikt voor Android 16).

## Werkwijze
- **"ga door" (besluit Tartaruzz 11-12-2026):** typt Tartaruzz alleen "ga door" (ook na `/clear` of een nieuwe sessie), dan direct verder met de eerste open taak onder "Volgende taak" in `PROJECT_STATUS.md`, zonder eerst te vragen. Wel eerst kort zeggen waarmee je verdergaat.
- Kleine stappen. Per stap: doel in 1–2 zinnen → wijzigingen → bouwen → testen op de telefoon → korte status.
- **Vanaf fase 3 (besluit Tartaruzz 11-11-2026): zelfstandig doorwerken.** Alleen stoppen en vragen bij: nieuwe bibliotheek buiten de goedgekeurde lijst, downloads, verwijderen, ontwerp-/productkeuzes, problemen die een beslissing vragen, of iets dat Tartaruzz zelf op de telefoon moet doen.
- Goedgekeurde bibliotheken fase 3: Room 2.8.x + KSP, DataStore Preferences, Lifecycle ViewModel/Runtime Compose (+ bijwerken van bestaande versies, stap 3.0).
- Goedgekeurde bibliotheken fase 4 (11-11-2026): WorkManager 2.12.x, Tesseract4Android 4.8.x (+ JitPack-repository, alleen voor deze bibliotheek) + Nederlands taalbestand (tessdata). Lange verwerking met melding (toestemming meldingen vragen).
- Goedgekeurd 11-12-2026 (aanbevelingen 1–7 in `docs/AANBEVELINGEN.md`, alle "ja"): constrained decoding/JSON van LiteRT-LM; EmbeddingGemma 2 text 270M (Apache-2.0, model-download) voor zoeken op betekenis; **sherpa-onnx (Apache-2.0) + Piper-stem in de app** (espeak-ng GPL is geaccepteerd zolang de app privé is); Gemma 4 beeld/audio; eigen FSRS-implementatie; Snowball Nederlandse stemmer (BSD, één bestand met bronvermelding); markmap (MIT, offline in WebView). Ook ja: samenvatten in lagen, kruiswoordpuzzel, Anki-koppeling. **Nee:** Gemma 4 E4B (te traag), wetten.overheid.nl-import (app is voor álle documenten), Colibri (pc-motor, zie AANBEVELINGEN). Tekst selecteren: wachten tot `androidx.pdf` 1.0 stabiel is.
- Hulpmiddelen van Claude die we gebruiken: **phone-harness** (skill, testtelefoon S22+ via adb; `phone-harness --doctor android`), **UI/UX Pro Max** (lokaal: `py -3 ~/.claude/plugins/marketplaces/ui-ux-pro-max-skill/.claude/skills/ui-ux-pro-max/scripts/search.py "<query>" --stack jetpack-compose`, plus `references/pro-rules.md`), **Android-skills van Google** (`~/.claude/plugins/marketplaces/android-skills/`: o.a. `device-ai/litert/litert-lm`, `jetpack-compose/jetpack-compose-performance`, `system/edge-to-edge`, `testing/testing-setup`), **context7** (actuele bibliotheekdocumentatie).
- Zeg nooit dat iets werkt als het niet gebouwd en getest is.
- Modi: BUILD (standaard), DEBUG (gerichte fix, geen herhaling), REVIEW (alleen relevante bevindingen).
- Bestaande code eerst lezen; alleen wijzigen wat nodig is. Leg nieuwe begrippen kort uit.
- Geen destructieve acties (verwijderen, overschrijven buiten de stap, `git reset --hard`, force-push) zonder expliciete toestemming.

## Commando's
- Bouwen: `.\gradlew.bat assembleDebug`
- Unit tests: `.\gradlew.bat testDebugUnitTest` · Lint: `.\gradlew.bat lintDebug`
- Installeren: `adb install -r app\build\outputs\apk\debug\app-debug.apk`
- Scripts komen in `scripts\` (PowerShell, idempotent, met J/N-bevestiging bij wijzigingen, compatibel met 5.1, opgeslagen als UTF-8 met BOM).

## Git en GitHub
- Repo `DocuMind` op GitHub, **privé**. Branch `main` moet altijd bouwen.
- Na elke geteste stap: zelf committen en pushen (besluit 11-11-2026), daarna korte samenvatting in de chat. Nooit force-push of geschiedenis herschrijven.
- Commitberichten: `faseN: korte omschrijving`. Tag per afgeronde fase (`v0.N.0`).
- Nooit committen: `local.properties`, `*.jks`/`*.keystore`, modelbestanden (`*.litertlm`, `*.task`, `*.tflite`, `*.gguf`), APK's, persoonlijke PDF's, `backup-user-path-*.txt`.
- Testdata alleen openbaar (bijv. wetteksten van wetten.overheid.nl) in `testdata/`.

## Afgerond
- Fase 4 (documentverwerking, `v0.4.0`), 4b (voorlezen, leesmodus, notities, delen, `v0.5.0`) en 5 (lokale AI, `v0.6.0`, 11-12-2026). Details in `PROJECT_STATUS.md`.
- **Ontwerp (besluiten Tartaruzz 11-12-2026):** geen startmenu; vier hoofdschermen Documenten · Zoeken · AI · Studeren in een **zwevende, compacte pil** onderin (alleen pictogrammen, **+** in het midden: PDF importeren / op AI nieuw gesprek). Bibliotheek is opgegaan in Documenten. Nieuwe studiefuncties komen in het tabblad Studeren. Niet terug naar tegels of een vaste balk zonder overleg.
- **Gamificatie (XP, levels, badges, paletten) is verwijderd** (besluit Tartaruzz 11-12-2026: geen toegevoegde waarde). Niet opnieuw voorstellen; code staat nog in tag `v0.5.0`.
- Nog voor later (fase 6): kruiswoordpuzzel uit belangrijke woorden, AI-kleurtags. Geen code van GPL-apps overnemen. Onderzoek naar bruikbare projecten en voorgestelde volgorde: `docs/AANBEVELINGEN.md` (12-2026).

## Fase 5 – plan (lokale AI) — besluiten Tartaruzz 11-11-2026
- Bibliotheek LiteRT-LM `com.google.ai.edge.litertlm:litertlm-android` 0.19.x (Apache-2.0; deps gson, kotlin-reflect, coroutines) goedgekeurd.
- Model Gemma 4 E2B `gemma-4-E2B-it.litertlm` (2,6 GB, Apache-2.0, niet afgeschermd). Claude downloadt het op de pc naar `Desktop\app\modellen` (buiten Git) en zet het via ADB op de telefoon; in de app ook importeren via Instellingen. Gesprekken worden lokaal bewaard (per gesprek te verwijderen).
1. 5.1 Model: `LiteRtLmEngine` achter `LlmEngine`, model importeren (bestandskiezer → `noBackupFilesDir/model`, ruimtecontrole, voortgang), status/verwijderen in Instellingen, GPU proberen → anders CPU, snelheid meten (vervangt stap 1.7).
2. 5.2 AI-chat: gesprekken in Room, antwoord verschijnt woord voor woord, stoppen, lange gesprekken inkorten.
3. 5.3 Vragen over documenten (RAG): zoeken in `stukken`/FTS → beste fragmenten in de prompt → antwoord in het Nederlands met bronnen "(p. 12)", tik = viewer op die pagina; "niet gevonden in het document" als het er niet staat.
4. 5.4 Vanuit de viewer: "Vraag over dit document"; kiezen tussen één document of alle documenten.
5. 5.5 Geheugen en snelheid: model uitladen bij niet-gebruik, foutafhandeling (te weinig geheugen/ruimte), metingen op de S22+.
6. 5.6 Eindtest, status, versie 0.6.0, tag `v0.6.0`.
