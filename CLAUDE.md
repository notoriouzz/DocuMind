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
- PDF: ingebouwde `PdfRenderer` (API 35+). OCR: **Tesseract4Android** (Apache-2.0, via JitPack) met Nederlands taalbestand in de app (besluit Tartaruzz 11-11-2026; ML Kit afgewezen vanwege Play-services/Firebase-hulpbibliotheken).
- AI: LiteRT-LM + Gemma 4 E2B; model wordt door de gebruiker geïmporteerd, nooit in de APK of Git.
- **Verboden:** Google Play-services, Firebase, betaalde API's, verplichte accounts of cloud. Elke nieuwe bibliotheek eerst voorleggen (licentie, onderhoud, geschikt voor Android 16).

## Werkwijze
- Kleine stappen. Per stap: doel in 1–2 zinnen → wijzigingen → bouwen → testen op de telefoon → korte status.
- **Vanaf fase 3 (besluit Tartaruzz 11-11-2026): zelfstandig doorwerken.** Alleen stoppen en vragen bij: nieuwe bibliotheek buiten de goedgekeurde lijst, downloads, verwijderen, ontwerp-/productkeuzes, problemen die een beslissing vragen, of iets dat Tartaruzz zelf op de telefoon moet doen.
- Goedgekeurde bibliotheken fase 3: Room 2.8.x + KSP, DataStore Preferences, Lifecycle ViewModel/Runtime Compose (+ bijwerken van bestaande versies, stap 3.0).
- Goedgekeurde bibliotheken fase 4 (11-11-2026): WorkManager 2.12.x, Tesseract4Android 4.8.x (+ JitPack-repository, alleen voor deze bibliotheek) + Nederlands taalbestand (tessdata). Lange verwerking met melding (toestemming meldingen vragen).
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

## Fase 4 – plan (documentverwerking)
Fase 3 is afgerond (tag `v0.3.0`). Doel: de tekst van elk document beschikbaar en doorzoekbaar maken, als basis voor de AI in fase 5.
1. 4.0 Beslissingen (genomen 11-11-2026): OCR = Tesseract, WorkManager goedgekeurd, melding bij lang verwerken.
2. 4.1 Tekst per pagina: `PdfRenderer.Page.getTextContents()` (API 35+) → tabel `paginas` (document, paginanummer, tekst, bron PDF/OCR). Verwerkingsstatus per document (wacht/bezig/klaar/fout + voortgang). Eerste databasemigratie v1 → v2, met test.
3. 4.2 Achtergrondverwerking (WorkManager): start automatisch na import, hervat na afbreken (klaar-pagina's overslaan), voortgang in de documentenlijst ("Tekst lezen… 120/417"), ook voor bestaande documenten.
4. 4.3 OCR voor pagina's zonder tekst (gescand): pagina scherp renderen → tekstherkenning (Nederlands) → opslaan met bron OCR.
5. 4.4 Zoeken in de inhoud: FTS4-index op paginatekst; zoeken in alle documenten met resultaten "pagina X: …fragment…" → tik opent de viewer op die pagina; zoeken binnen één document in de viewer (vorige/volgende).
6. 4.5 Structuur: koppen herkennen (Boek, Hoofdstuk, Titel, Afdeling, Paragraaf/§, Artikel) → inhoudsopgave per document; in de viewer "Inhoud" om naar een onderdeel te springen. Valt terug op paginabereiken als er niets herkend wordt.
7. 4.6 Tekststukken voor de AI (fase 5): stukken van ± 400 woorden met paginanummer in tabel `stukken`.
8. 4.7 Eindtest: Omgevingsbesluit (417 p.), Aanvullingsbesluit (2087 p.), zelfgemaakte gescande PDF; verwerkingstijd, geheugen, zoeken; status, tag `v0.4.0`.

## Fase 4b – plan (lezen, luisteren, delen, gamificatie; zonder AI) — afgerond, tag `v0.5.0`
Besluit Tartaruzz 11-11-2026: opties A + C + eigen wensen. Geen code van GPL-apps overnemen (MJ PDF, piper1-gpl, SherpaTTS zijn GPL-3.0); alleen ideeën.
1. 4b.1 Voorlezen via de officiële Android-voorleesfunctie (`TextToSpeech`), werkt met elk geïnstalleerd voorleesprogramma (Google Spraakservices, SherpaTTS, eSpeak, RHVoice). Is er geen programma (zoals nu op de S22+), dan uitleg + knoppen naar Android-instellingen/installatie. Voorlezen vanaf huidige pagina, pauze, snelheid, pagina loopt mee.
2. 4b.2 Leesmodus: PDF-viewer met oogvriendelijke achtergrond (beige/sepia, nacht) via kleurfilter, vloeiend doorlopende pagina's; plus tekstweergave met instelbare lettergrootte.
3. 4b.3 Bladwijzers, notities per pagina, woorden markeren (eigen woordenlijst, gekleurd over de pagina via tekstposities).
4. 4b.4 Delen via het Android-deelmenu (FileProvider): PDF's nu, samenvattingen/notities zodra die bestaan.
5. 4b.5 Gamificatie (aan/uit in Instellingen, standaard aan): XP per actie in Room (bijv. 1/pagina gelezen, 10 notitie, 25 flashcard, 50 samenvatting), levels met XP-balk in de kop en "Level omhoog"-melding, beloningen per level (extra kleurenpaletten/thema's, badge-plekken), dagelijkse uitdagingen uit een JSON-lijst in de app ("Lees 1/5/20 pagina's"), reset per dag, voortgangsbalk, streak-badge.
6. Later: kruiswoordpuzzel uit belangrijke woorden (eigen generator; woorden handmatig/flashcards, in fase 5/6 ook door AI) en AI-kleurtags voor belangrijke woorden (fase 5/6), XP voor quiz/flashcards/samenvattingen (fase 6).
