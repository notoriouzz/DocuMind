# CLAUDE.md – DocuMind

Dit bestand wordt bij elke start automatisch gelezen. Houd het kort.

## Wie en wat
- Gebruiker: Tartaruzz, **absolute beginner** (geen ervaring met Kotlin, Gradle, Git). Communiceer in het **Nederlands**, kort en concreet.
- Project: DocuMind, offline Android-app voor documentanalyse en studiemateriaal (zie `docs/ANALYSE.md`). **Open source, GPL-3.0** (besluit Tartaruzz 12-12-2026, nodig voor de ingebouwde stem met espeak-ng). Maker in de app en documentatie: **Tartaruzz**.
- Lees bij de start van elke sessie `PROJECT_STATUS.md`. Werk het bij na elke afgeronde stap en geef na elke fase een korte status.

- **De Android-app gaat voor (besluit Tartaruzz 12-12-2026).** De Windows-versie staat op pauze: alleen als 68 pagina's samenvatten ± 5 minuten duurt, en dat haalt deze laptop niet. Onderzoek: `docs/WINDOWS.md`.
- **Geen kruiswoordpuzzel, mindmap, Anki-koppeling, flashcards door de AI of woorden kleuren door de AI** (besluiten Tartaruzz 12-12 en 23-12-2026). Niet opnieuw voorstellen. Kaartjes schrijf je zelf, komen uit Quizlet (kopiëren/plakken: Quizlet heeft geen API) of uit vragen met "Antwoord:" in het document. Zelf woorden een kleur geven blijft.
- **Voorlezen is de belangrijkste functie** (Tartaruzz 23-12-2026); het plan staat onder "Volgende taak" in `PROJECT_STATUS.md`.

## Omgeving
- Windows 11, PowerShell 7 (`pwsh`) en 5.1, Android Studio 2026.2.2, `JAVA_HOME` = Studio-JBR (JDK 25), `ANDROID_HOME` = `%LOCALAPPDATA%\Android\Sdk`.
- Testtoestel (serienummer: `adb devices`): Galaxy S22+ (SM-S906B, Exynos 2200, 8 GB), sinds 12-2026 LineageOS 24.0 = Android 17 (API 37), via USB-ADB (`adb` staat in PATH). App bedienen via adb: `. .\scripts\ui-hulp.ps1`.
- Git + `gh` ingesteld en ingelogd (account `notoriouzz`, noreply-e-mail).

## Vaste technische keuzes (niet wijzigen zonder overleg)
- Kotlin, Jetpack Compose (Material 3), MVVM, één app-module met pakketscheiding (`ui`, `navigation`, `data`, `invoer`, `pdf`, `ocr`, `ai`, `rag`, `study`, `work`), handmatige DI via `AppContainer`.
- `minSdk 36`, `targetSdk 37`, `compileSdk 37.1`; alleen arm64. Package `nl.documind.app`.
- Room (+FTS4), DataStore, WorkManager, Navigation Compose, kotlinx.serialization.
- PDF: ingebouwde `PdfRenderer` (API 35+). OCR: **Tesseract4Android** (Apache-2.0, via JitPack) met taalbestanden in de app (sinds 24-12-2026 nl, en, de, fr, es) (besluit Tartaruzz 11-11-2026; ML Kit afgewezen vanwege Play-services/Firebase-hulpbibliotheken).
- AI: LiteRT-LM + Gemma 4 E2B; model wordt door de gebruiker geïmporteerd, nooit in de APK of Git.
- **Verboden:** Google Play-services, Firebase, betaalde API's, verplichte accounts of cloud. Elke nieuwe bibliotheek eerst voorleggen (licentie, onderhoud, geschikt voor Android 17).

## Werkwijze
- **"ga door" (besluit Tartaruzz 11-12-2026):** typt Tartaruzz alleen "ga door" (ook na `/clear` of een nieuwe sessie), dan direct verder met de eerste open taak onder "Volgende taak" in `PROJECT_STATUS.md`, zonder eerst te vragen. Wel eerst kort zeggen waarmee je verdergaat.
- **Geen bevestiging vragen (besluit Tartaruzz 11-12-2026):** niet vragen "zal ik doorgaan?". Na elk afgerond onderwerp: documentatie bijwerken (`PROJECT_STATUS.md`, en README/CLAUDE.md waar nodig), committen, pushen. Ideeën, alternatieven of betere opties wél altijd melden.
- Kleine stappen. Per stap: doel in 1–2 zinnen → wijzigingen → bouwen → testen op de telefoon → korte status.
- **Vanaf fase 3 (besluit Tartaruzz 11-11-2026): zelfstandig doorwerken.** Alleen stoppen en vragen bij: nieuwe bibliotheek buiten de goedgekeurde lijst, downloads, verwijderen, ontwerp-/productkeuzes, problemen die een beslissing vragen, of iets dat Tartaruzz zelf op de telefoon moet doen.
- Goedgekeurde bibliotheken fase 3: Room 2.8.x + KSP, DataStore Preferences, Lifecycle ViewModel/Runtime Compose (+ bijwerken van bestaande versies, stap 3.0).
- Goedgekeurde bibliotheken fase 4 (11-11-2026): WorkManager 2.12.x, Tesseract4Android 4.8.x (+ JitPack-repository, alleen voor deze bibliotheek) + Nederlands taalbestand (tessdata). Lange verwerking met melding (toestemming meldingen vragen).
- Goedgekeurd 11-12-2026 (aanbevelingen 1–7 in `docs/AANBEVELINGEN.md`, alle "ja"): constrained decoding/JSON van LiteRT-LM; EmbeddingGemma 2 text 270M (Apache-2.0, model-download) voor zoeken op betekenis; **sherpa-onnx (Apache-2.0) + Piper-stem in de app** (espeak-ng GPL-3.0, daarom is de app GPL-3.0); Gemma 4 beeld/audio; eigen FSRS-implementatie; Snowball Nederlandse stemmer (BSD, één bestand met bronvermelding). Ook ja: samenvatten in lagen. **Nee:** Gemma 4 E4B (te traag), wetten.overheid.nl-import (app is voor álle documenten), Colibri (pc-motor, zie AANBEVELINGEN). Tekst selecteren: wachten tot `androidx.pdf` 1.0 stabiel is.
- Hulpmiddelen van Claude die we gebruiken: **phone-harness** (skill, testtelefoon S22+ via adb; `phone-harness --doctor android`), **UI/UX Pro Max** (lokaal: `py -3 ~/.claude/plugins/marketplaces/ui-ux-pro-max-skill/.claude/skills/ui-ux-pro-max/scripts/search.py "<query>" --stack jetpack-compose`, plus `references/pro-rules.md`), **Android-skills van Google** (`~/.claude/plugins/marketplaces/android-skills/`: o.a. `device-ai/litert/litert-lm`, `jetpack-compose/jetpack-compose-performance`, `system/edge-to-edge`, `testing/testing-setup`), **context7** (actuele bibliotheekdocumentatie).
- Zeg nooit dat iets werkt als het niet gebouwd en getest is.
- **Geen lange tests op de telefoon zonder vragen (Tartaruzz 12-12-2026):** een paar minuten AI-werk mag; langer eerst voorleggen met de verwachte tijd. Altijd melden hoeveel pagina's en hoelang.
- Modi: BUILD (standaard), DEBUG (gerichte fix, geen herhaling), REVIEW (alleen relevante bevindingen).
- Bestaande code eerst lezen; alleen wijzigen wat nodig is. Leg nieuwe begrippen kort uit.
- Geen destructieve acties (verwijderen, overschrijven buiten de stap, `git reset --hard`, force-push) zonder expliciete toestemming.

## Commando's
- Bouwen: `.\gradlew.bat assembleDebug`
- Unit tests: `.\gradlew.bat testDebugUnitTest` · Lint: `.\gradlew.bat lintDebug`
- Installeren (debug, voor tests): `adb install -r app\build\outputs\apk\debug\app-debug.apk`
- **Release op de telefoon (altijd na het testen terugzetten, 3× zo snel):** `.\gradlew.bat installRelease`. `run-as` werkt alleen met de debug-versie.
- **Uitbrengen op GitHub (alleen na akkoord):** versie ophogen in `app/build.gradle.kts`, alles naar `main`, dan `powershell -ExecutionPolicy Bypass -File scripts\uitbrengen.ps1 -Notities <bestand>`. Het bestand heet altijd `DocuMind-v<versie>.apk`; het script zet daarna de Download-knop in beide README's om. Eerst proberen met `-Proef`.
- Alles in één keer (bouwen, unit tests, lint, installeren, telefoontests, starttest): `.\scripts\test-alles.ps1 -Ja`
- Telefoontests: `.\gradlew.bat connectedDebugAndroidTest "-Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true"`. **Altijd met die vlag**, ook bij één testklasse: anders wist Gradle na afloop de app, inclusief modellen en documenten. Aanhalingstekens zijn nodig: PowerShell knipt `-Pandroid.…` anders bij de punt in tweeën.
- AI-kwaliteitstest (± 2 min per variant, uitslag in Logcat-tag `DocuMindKwaliteit`): `.\gradlew.bat connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.ai=1" "-Pandroid.testInstrumentationRunnerArguments.class=nl.documind.app.ai.AiKwaliteitTest" "-Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true"`
- Voorleesstemmen (Nederlands en Engels) vóór de eerste bouw ophalen: `.\scripts\haal-stem.ps1` (staan niet in Git).
- Taaltest van de AI (± 5 min op de S22+): als hierboven, met klasse `nl.documind.app.ai.TaalKwaliteitTest`.
- Scripts komen in `scripts\` (PowerShell, idempotent, met J/N-bevestiging bij wijzigingen, compatibel met 5.1, opgeslagen als UTF-8 met BOM).

## Git en GitHub
- **GitHub-pagina in twee talen (besluit Tartaruzz 13-12-2026):** Engels is de basis (`README.md`, `CONTRIBUTING.md`), Nederlands ernaast (`README.nl.md`, `CONTRIBUTING.nl.md`). Altijd allebei bijwerken. Functies kort houden; badges: licentie, platform, taal, download.
- **Geen reservekopie-functie in de app** (besluit Tartaruzz 13-12-2026). Niet opnieuw voorstellen.
- Repo `notoriouzz/DocuMind` op GitHub, open source (GPL-3.0). Branch `main` moet altijd bouwen.
- **De repo is openbaar sinds 13-12-2026 (besluit Tartaruzz).** Alles wat je pusht is meteen voor iedereen zichtbaar, dus de controle hieronder vóór elke push is verplicht.
- **Geen persoonsgegevens in de repo** (ook niet in commitberichten): geen echte naam (schrijf "Tartaruzz"), geen e-mailadres, geen pc-paden met gebruikersnaam (schrijf `$env:USERPROFILE\...` of `Desktop\app\...`), geen serienummers. Geschiedenis is op 12-12-2026 opgeschoond. Controle vóór elke push: `git grep -n -i -E "<voornaam>|<serienummer>"` geeft niets.
- Na elke geteste stap: zelf committen en pushen (besluit 11-11-2026), daarna korte samenvatting in de chat. Nooit force-push of geschiedenis herschrijven (eenmalige uitzondering: opschonen 12-12-2026, met toestemming).
- Commitberichten: `faseN: korte omschrijving`. Tag per afgeronde fase (`v0.N.0`).
- Nooit committen: `local.properties`, `*.jks`/`*.keystore`, modelbestanden (`*.litertlm`, `*.task`, `*.tflite`, `*.gguf`), APK's, persoonlijke PDF's, `backup-user-path-*.txt`.
- Testdata alleen openbaar (bijv. wetteksten van wetten.overheid.nl) in `testdata/`.

## Afgerond
- Fase 4 (documentverwerking, `v0.4.0`), 4b (voorlezen, leesmodus, notities, delen, `v0.5.0`), 5 (lokale AI, `v0.6.0`, 11-12-2026), 6 (studiefuncties, `v0.7.0`, 12-12-2026), 7 (optimalisatie, `v0.8.0`, 12-12-2026), 8 (eindproduct, `v1.0.0`, 13-12-2026), 9 (`v1.1.0`), 10 (`v1.2.0`), 11 (talen, `v1.3.0`, 24-12-2026) en 12 (`v1.4.0`, 25-12-2026). Details in `PROJECT_STATUS.md`.
- **Ontwerp (besluiten Tartaruzz 11-12-2026):** geen startmenu; vier hoofdschermen Documenten · Zoeken en vragen · Studeren · Instellingen in een **zwevende, compacte pil** onderin (alleen pictogrammen, **+** in het midden: document toevoegen). Zoeken en AI zijn sinds 23-12-2026 één scherm. Bibliotheek is opgegaan in Documenten. Nieuwe studiefuncties komen in het tabblad Studeren. Niet terug naar tegels of een vaste balk zonder overleg. **Stijl Papier (23-12-2026):** licht en donker, regels met dunne lijnen, geen voorbeeldpagina's, geen dynamische kleuren; nieuwe schermen bouwen met `ui/Regel.kt` (`Regel`, `Kopje`, `Kaart`, `Uitgelicht`).
- **Gamificatie (XP, levels, badges, paletten) is verwijderd** (besluit Tartaruzz 11-12-2026: geen toegevoegde waarde). Niet opnieuw voorstellen; code staat nog in tag `v0.5.0`.
- Code of bestanden van andere projecten alleen met een licentie die bij GPL-3.0 past (GPL-3.0, Apache-2.0, MIT, BSD, CC0; **niet** GPL-2.0-only), met bronvermelding in `docs/LICENTIES.md` én in `OnderdelenScherm.kt` (Instellingen → Open-source onderdelen, met de licentietekst in `assets/licenties/`). Nieuwe functie? Ook een onderwerp in de Handleiding (`HandleidingScherm.kt`). Onderzoek naar bruikbare projecten en voorgestelde volgorde: `docs/AANBEVELINGEN.md` (12-2026).

## Valkuilen
- **Teksten staan in twee talen (24-12-2026):** Engels in `res/values`, Nederlands in `res/values-nl`. Altijd allebei bijwerken, met dezelfde namen en `%1$s`. Buiten Compose zonder Context: `Taal.scherm(nl, en)`. Engels testen: `adb shell cmd locale set-app-locales nl.documind.app --locales en-US`, daarna terug met `--locales ""`.
- **Taal van de AI (besluit Tartaruzz 24-12-2026):** antwoord in de taal van de vraag, samenvatting in de taal van het document, een uitdrukkelijk verzoek gaat voor (`ai/Taal.kt`). Geen vaste antwoordtaal in opdrachten zetten.
- **Scherm van de telefoon aanhouden bij AI-tests** (`adb shell svc power stayon usb`, daarna `false`): met het scherm uit stond de test stil. Geluid uit: `adb shell cmd audio set-volume 3 0`; `cmd media_session volume --set` deed niets.
- **Sleutel van de app** staat in `$env:USERPROFILE\appkeys\documind\` (buiten Git, door Tartaruzz daarheen verplaatst). Nooit verwijderen, vervangen, tonen of committen. App-gegevens van de telefoon kopiëren: debug-versie installeren, dan `adb exec-out "run-as nl.documind.app tar -cf - databases files no_backup"` in Git Bash (PowerShell maakt het bestand stuk); 2,7 GB, ± 5 min.
- **Snelheid van de AI is uitgezocht (12-12-2026):** speculative decoding (MTP) en een kleiner contextvenster leveren op deze telefoon niets bruikbaars op. Pas opnieuw meten bij een nieuwe LiteRT-LM of een ander model.
- **Voorlezen loopt via de hele app** (`Voorlezer` in `AppContainer`), niet via het leesscherm. Geluid op de achtergrond kan op Android 17 alleen met `VoorleesService`; die starten terwijl de app in beeld is. Controle zonder geluid: `adb shell "dumpsys audio | grep 'playback muted for nl.documind'"` geeft geen nieuwe regel. `uiautomator dump` werkt niet terwijl er voorgelezen wordt: eerst pauzeren of een foto maken.
- **Nieuwe databaseversie?** Bouw `assembleDebugAndroidTest` daarna nog een keer: het nieuwe schema (`app/schemas/…/N.json`) zit pas bij de tweede bouw in het testpakket. Een stapel kan zonder document bestaan (`documentId` null, `paginaNr` = `GEEN_PAGINA`).
- **Stembestanden gewijzigd** (ook de lijst in `build.gradle.kts`)? Dan `IngebouwdeStem.VERSIE` ophogen.
- **AI-modellen testen op de laptop (16 GB):** eerst het vrije geheugen controleren en nooit twee modellen tegelijk. Via LM Studio zakte het tot 0,5 GB vrij. `llama-server` rechtstreeks starten, met bewaking, en daarna afsluiten.
- **sherpa-onnx 2.x niet gebruiken:** daar is espeak-ng uit, Piper-stemmen geven dan stil "Failed to convert … to token IDs". Blijf op 1.13.x (AAR in `app/libs`, alleen arm64).
- **Vaste vorm uit de AI:** `patroon` (regex) gebruiken, geen JSON-schema: met JSON schrijft het model soms honderden lege regels (± 2× zo traag, gemeten 12-12-2026).
- **Het model bedenkt geen betrouwbare foute antwoorden** en ± 1 op de 4 AI-kaartjes klopt inhoudelijk niet (gemeten 12-12-2026). Waar het kan tekst uit het document zelf gebruiken; AI-uitvoer altijd laten nakijken of nalezen.
- **Beeld en geluid (gemeten 12-12-2026):** stuur bij een pagina altijd de tekst mee, want uit alleen het beeld leest het model kleine letters fout; meer dan 280 beeldtokens kan dit model niet. Laat spraak eerst uitschrijven (`Spraak.OPDRACHT`), niet meteen beantwoorden. Dit deel kost ± 700 MB extra en wordt daarom pas geladen als het nodig is.
- **LibreOffice op de pc nooit naar txt laten omzetten** (`--convert-to txt`): het schreef een tijdelijk bestand van 36 GB vol. Altijd met een tijdslimiet (`timeout 60`). Testbestanden in andere soorten: zie `app/src/androidTest/assets/invoer`.
- **Delen testen met `adb am start`** geeft geen leesrecht voor `EXTRA_STREAM`; "bestand kon niet worden gelezen" is dan geen fout van de app. `-a VIEW -d content://… --grant-read-uri-permission` werkt wel.
- Database op de telefoon lezen: SQL naar `/data/local/tmp/k.sql` pushen, dan `adb shell "run-as nl.documind.app sh -c 'sqlite3 databases/documind.db < /data/local/tmp/k.sql'"`. In Git Bash eerst `export MSYS_NO_PATHCONV=1` en pc-paden als `C:/...` schrijven.
- **AI-downloads (`AiToevoegenScherm.kt`):** de links wijzen naar vaste versies op Hugging Face, want het bestand onder dezelfde naam is op 14-12-2026 vervangen. Browsers bewaren het soms als `ee3c29….bin`: herken het aan de grootte, nooit aan de naam. Nieuwe versie? Eerst testen met `AiKwaliteitTest` (variant H), `SamenvatKwaliteitTest` en `ZintuigenKwaliteitTest` (samen ± 4 min per model), dan link en `ZOEK_BYTES` aanpassen. Dezelfde test herhalen heeft geen zin: zelfde invoer gaf letterlijk dezelfde uitvoer.
- Modellen staan op de telefoon in `no_backup/model/` (`model.litertlm`, `zoekmodel.litertlm`), stem in `no_backup/stem/`; op de pc in `Desktop\app\modellen`.
- Structuur/inhoudsopgave heeft een versienummer (`StructuurBouwer.VERSIE`): ophogen laat de app alle documenten opnieuw indelen.
