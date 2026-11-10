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
- Kleine stappen. Per stap: doel in 1–2 zinnen → wijzigingen → bouwen → testen op de telefoon → korte status.
- **Vanaf fase 3 (besluit Tartaruzz 11-11-2026): zelfstandig doorwerken.** Alleen stoppen en vragen bij: nieuwe bibliotheek buiten de goedgekeurde lijst, downloads, verwijderen, ontwerp-/productkeuzes, problemen die een beslissing vragen, of iets dat Tartaruzz zelf op de telefoon moet doen.
- Goedgekeurde bibliotheken fase 3: Room 2.8.x + KSP, DataStore Preferences, Lifecycle ViewModel/Runtime Compose (+ bijwerken van bestaande versies, stap 3.0).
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

## Fase 3 – plan (documentbeheer)
Fase 2 is afgerond (tag `v0.2.0`). Tekst uitlezen, OCR en zoeken in de inhoud horen bij fase 4.
1. 3.0 Onderhoud: Kotlin en bibliotheken bijwerken (lint-waarschuwingen), overbodig `android:label` weg, Kotlin-daemon controleren.
2. 3.1 App-logo: adaptief pictogram (document met mindmap) + monochroom, kopie in `docs/logo.svg`.
3. 3.2 Opslag: Room (+KSP), DataStore, lifecycle-viewmodel-compose. Database met documenten, mappen, tags (+koppeltabel); DAO's, `DocumentRepository` via `AppContainer`; tests.
4. 3.3 PDF importeren: bestandskiezer (SAF, meerdere tegelijk), kopie in app-privé map, aantal pagina's (`PdfRenderer`), dubbele herkennen (SHA-256), vrije ruimte controleren, duidelijke fout bij beveiligde/beschadigde PDF.
5. 3.4 Documentenscherm (ViewModel + StateFlow): lijst met miniatuur van pagina 1, titel, pagina's, datum; sorteren, hernoemen, verwijderen met bevestiging.
6. 3.5 PDF-viewer: pagina's renderen, scrollen, zoomen, naar pagina springen, laatst gelezen pagina onthouden, beperkt geheugengebruik.
7. 3.6 Bibliotheek: mappen, tags, favorieten, zoeken op titel, filteren.
8. 3.7 Instellingen (DataStore): thema systeem/licht/donker, dynamische kleuren aan/uit, opslaggebruik.
9. 3.8 Eindtest met openbare test-PDF's (wetten.overheid.nl, ook één groot document), status bijwerken, tag `v0.3.0`.
