# CLAUDE.md – DocuMind

Dit bestand wordt bij elke start automatisch gelezen. Houd het kort.

## Wie en wat
- Gebruiker: Tartaruzz, **absolute beginner** (geen ervaring met Kotlin, Gradle, Git). Communiceer in het **Nederlands**, kort en concreet.
- Project: DocuMind, offline Android-app voor documentanalyse en studiemateriaal (zie `docs/ANALYSE.md`).
- Lees bij de start van elke sessie `PROJECT_STATUS.md`. Werk het bij na elke afgeronde stap en geef na elke fase een korte status.

## Omgeving
- Windows 11, PowerShell 7 (`pwsh`) en 5.1, Android Studio 2026.2.2, `JAVA_HOME` = Studio-JBR (JDK 25), `ANDROID_HOME` = `%LOCALAPPDATA%\Android\Sdk`.
- Testtoestel: Galaxy S22+ (SM-S906B, Exynos 2200, 8 GB), LineageOS for microG 23.2 = Android 16, via USB-ADB (`adb` staat in PATH).
- Git + `gh` ingesteld en ingelogd (account `notoriouzz`, noreply-e-mail).

## Vaste technische keuzes (niet wijzigen zonder overleg)
- Kotlin, Jetpack Compose (Material 3), MVVM, één app-module met pakketscheiding (`ui`, `navigation`, `data`, `pdf`, `ocr`, `ai`, `rag`, `study`, `work`), handmatige DI via `AppContainer`.
- `minSdk 36`; compile/target zoals het project aangemaakt is. Package `nl.documind.app`.
- Room (+FTS4), DataStore, WorkManager, Navigation Compose, kotlinx.serialization.
- PDF: ingebouwde `PdfRenderer` (API 35+). OCR: ML Kit **gebundelde** variant.
- AI: LiteRT-LM + Gemma 4 E2B; model wordt door de gebruiker geïmporteerd, nooit in de APK of Git.
- **Verboden:** Google Play-services, Firebase, betaalde API's, verplichte accounts of cloud. Elke nieuwe bibliotheek eerst voorleggen (licentie, onderhoud, geschikt voor Android 16).

## Werkwijze
- Kleine stappen. Per stap: doel in 1–2 zinnen → wijzigingen → bouwen → testen op de telefoon → wachten op bevestiging van Tartaruzz.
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
- Vóór elke commit: `git status` + korte samenvatting tonen → Tartaruzz bevestigt → commit. Push alleen na aparte bevestiging.
- Commitberichten: `faseN: korte omschrijving`. Tag per afgeronde fase (`v0.N.0`).
- Nooit committen: `local.properties`, `*.jks`/`*.keystore`, modelbestanden (`*.litertlm`, `*.task`, `*.tflite`, `*.gguf`), APK's, persoonlijke PDF's, `backup-user-path-*.txt`.
- Testdata alleen openbaar (bijv. wetteksten van wetten.overheid.nl) in `testdata/`.

## Fase 2 – plan
1. 2.1 Bestaand project (gemaakt met de wizard) bouwen en de debug-APK op de telefoon installeren.
2. 2.2 `.gitignore`, `.gitattributes`, `README.md`; `git init`, eerste commit, `gh repo create DocuMind --private --source . --push`.
3. 2.3 Thema: rustig kleurenpalet, licht/donker, typografie, edge-to-edge.
4. 2.4 Navigation Compose: startscherm met 7 onderdelen (Documenten, AI-chat, Mindmaps, Flashcards, Quiz, Samenvattingen, Bibliotheek) + lege placeholderschermen + Instellingen.
5. 2.5 Pakketstructuur + `AppContainer`.
6. 2.6 Scripts: `build.ps1` (build + tests + lint), `installeer-app.ps1`, `test-alles.ps1`, `backup.ps1`.
7. 2.7 Testen op de telefoon, status bijwerken, tag `v0.2.0`.
