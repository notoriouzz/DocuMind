# DocuMind

<img src="docs/logo.svg" alt="DocuMind-logo" width="96">

Offline Android-app voor documentanalyse en studiemateriaal: PDF's importeren, doorzoeken, voorlezen en vragen stellen aan een lokaal AI-model. Alles draait op de telefoon, zonder cloud, account of advertenties.

> **English:** DocuMind is an offline Android app (Dutch interface) to import, search, read aloud and study PDF documents, with an on-device AI model (Gemma 4 via LiteRT-LM) that answers questions with page references. No cloud, no account, no Google Play services. Licensed under GPL-3.0.

Gemaakt door **Tartaruzz**. Open source onder de [GPL-3.0](LICENSE). Bijdragen zijn welkom: zie [CONTRIBUTING.md](CONTRIBUTING.md).

## Status (12-12-2026)
In ontwikkeling. **Fase 5 (lokale AI) is af: versie 0.6.0** (tag `v0.6.0`), inclusief zoeken op betekenis en een ingebouwde voorleesstem. Volgende: fase 6 (studiefuncties). Getest op een Galaxy S22+ met Android 17 (LineageOS 24). Minimaal Android 16 en een telefoon met ± 8 GB werkgeheugen voor de AI.

| Document | Waarvoor |
|---|---|
| `PROJECT_STATUS.md` | Wat klaar is, metingen, volgende stap |
| `CLAUDE.md` | Afspraken en werkwijze (dit project wordt gebouwd met Claude Code) |
| `docs/LICENTIES.md` | Alle gebruikte onderdelen met licentie en bron |
| `CONTRIBUTING.md` | Hoe je kunt bijdragen |
| `docs/ANALYSE.md` | Oorspronkelijke analyse |
| `docs/AANBEVELINGEN.md` | Onderzoek 12-2026: nuttige open-source projecten en ideeën, met licenties en voorgestelde volgorde |
| `docs/ontwerp-opties.html` | Ontwerpreview 12-2026 met opties A/B/C (gekozen: C) |
| `docs/pil-ontwerpen.html` | Drie mock-ups voor de zwevende balk (afgewezen; gebouwd is een compacte pil naar Tartaruzz' voorbeeld) |

Wat werkt:
- Navigatie met een zwevende pil onderin: Documenten, Zoeken, AI en Studeren, met in het midden een + (PDF importeren of nieuw gesprek)
- Documenten met filters (favorieten, mappen, tags), zoeken op titel en een kaart "Verder lezen"
- PDF's importeren, bekijken, zoeken in de tekst, inhoudsopgave, OCR voor gescande pagina's
- Voorlezen met een ingebouwde Nederlandse stem en meelezen (gesproken zin gemarkeerd), leesmodus, bladwijzers, notities, markeerwoorden, delen
- Zoeken op betekenis (optioneel klein zoekmodel EmbeddingGemma 2, 165 MB): de AI vindt ook tekst die het met andere woorden zegt
- AI op de telefoon (Gemma 4 E2B via LiteRT-LM, op de GPU): AI-chat met bewaarde gesprekken, vragen over je documenten met paginabronnen, "Vraag de AI over dit document" vanuit de viewer

- AI-antwoorden over documenten: op een vaste testlijst 5 à 6 van 6 goed, ± 13 s per vraag; het model gaat na 5 minuten zonder gebruik uit het geheugen

## Waar we gebleven zijn
- 11-12-2026: nieuw ontwerp gebouwd en getest (zwevende pil, Bibliotheek in Documenten, verder lezen, Studeren-tab) en een fout in de inhoudsopgave opgelost (zinnen die met "Hoofdstuk …" begonnen telden als kop).
- 11-12-2026: eindtest fase 5 klaar (LiteRT-LM 0.20.1, voorlezen werkt nu ook zonder standaard-voorleesprogramma), versie 0.6.0.
- 11-12-2026: zoeken op betekenis (5.7) klaar: woorden en betekenis samen, op de testlijst 6/9 tegen 5/9 alleen op woorden.
- 11-12-2026: voorlezen met een ingebouwde stem (5.8): geen apart voorleesprogramma meer nodig.
- 12-12-2026: open source gemaakt (GPL-3.0), maker Tartaruzz in Instellingen → Over, met de gebruikte onderdelen.
- Volgende: fase 6 (studiefuncties: samenvatten, flashcards, quiz, mindmap).

## Telefoon opnieuw inrichten (bijv. na een reset)
1. Op de telefoon: Ontwikkelaarsopties → **USB-foutopsporing** aan, kabel erin, "Toestaan" tikken.
2. App installeren en testen: `powershell -ExecutionPolicy Bypass -File scripts\test-alles.ps1`
3. AI-model erop zetten: in de app via Instellingen → AI-model → Model importeren (het bestand eerst naar de telefoon kopiëren), of via USB:
   ```powershell
   adb push $env:USERPROFILE\Desktop\app\modellen\gemma-4-E2B-it.litertlm /data/local/tmp/m.litertlm
   adb shell "run-as nl.documind.app sh -c 'mkdir -p no_backup/model && cp /data/local/tmp/m.litertlm no_backup/model/model.litertlm'"
   adb shell rm /data/local/tmp/m.litertlm
   ```
   Zoekmodel (optioneel, 165 MB) op dezelfde manier, of via Instellingen → Zoeken op betekenis:
   ```powershell
   adb push $env:USERPROFILE\Desktop\app\modellen\embeddinggemma-2-text-270m.litertlm /data/local/tmp/z.litertlm
   adb shell "run-as nl.documind.app sh -c 'cp /data/local/tmp/z.litertlm no_backup/model/zoekmodel.litertlm'"
   adb shell rm /data/local/tmp/z.litertlm
   ```
4. Voorlezen: de Nederlandse stem zit in de app (eerst één keer `scripts\haal-stem.ps1` uitvoeren vóór het bouwen; de stem staat niet in Git). Zonder stem gebruikt de app het voorleesprogramma van Android, bijvoorbeeld SherpaTTS via F-Droid met de stem **nl_NL-alex-medium**.
5. Testdocumenten staan in `testdata\` (openbare wetteksten); kopieer ze naar Downloads en importeer ze in de app.

## Techniek
Kotlin, Jetpack Compose (Material 3), Room (+FTS4), DataStore, WorkManager, PdfRenderer, Tesseract4Android (OCR), LiteRT-LM (AI). Minimaal Android 16 (API 36).

## Bouwen en installeren
Met de scripts (PowerShell 5.1 of 7):
```powershell
powershell -ExecutionPolicy Bypass -File scripts\build.ps1           # bouwen + unit tests + lint
powershell -ExecutionPolicy Bypass -File scripts\installeer-app.ps1  # APK op de telefoon zetten
powershell -ExecutionPolicy Bypass -File scripts\test-alles.ps1      # alles + starttest op de telefoon
powershell -ExecutionPolicy Bypass -File scripts\backup.ps1          # zip naar ..\backups
. .\scripts\ui-hulp.ps1                                               # Tik/Teksten/Foto: app bedienen via adb
```
Zijn er meer toestellen verbonden (bijv. een emulator)? Zet dan eerst `$env:ANDROID_SERIAL='<serienummer>'` (het nummer zie je met `adb devices`); `installeer-app.ps1` kiest anders zelf het echte toestel.
Of handmatig:
```powershell
.\gradlew.bat assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

## Let op
De AI-modellen zitten niet in deze repository en niet in de APK. Download ze zelf en importeer ze in de app:
- AI-model (Instellingen → AI-model): `gemma-4-E2B-it.litertlm` (2,6 GB, Apache-2.0) van [litert-community/gemma-4-E2B-it-litert-lm](https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm).
- Zoekmodel, optioneel (Instellingen → Zoeken op betekenis): `embeddinggemma-2-text-270m.litertlm` (165 MB) van [litert-community/embeddinggemma-2-text-270m-litert-lm](https://huggingface.co/litert-community/embeddinggemma-2-text-270m-litert-lm).
- Voorleesstem: wordt bij het bouwen in de app gezet met `scripts\haal-stem.ps1` (Piper `nl_NL-alex-medium`, CC0).

## Licentie
DocuMind valt onder de **GNU General Public License v3.0** ([LICENSE](LICENSE)). Je mag de app gebruiken, aanpassen en verspreiden, zolang je jouw versie ook onder de GPL-3.0 openbaar maakt. De GPL-3.0 is nodig omdat de ingebouwde stem espeak-ng (GPL-3.0) gebruikt. Alle andere onderdelen (Apache-2.0, MIT, BSD, CC0) passen daarbij; zie [docs/LICENTIES.md](docs/LICENTIES.md).

AI-kwaliteitstest (alleen handmatig, duurt minuten; de app blijft geïnstalleerd):
```powershell
$env:ANDROID_SERIAL='<serienummer>'
.\gradlew.bat connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.ai=1" "-Pandroid.testInstrumentationRunnerArguments.class=nl.documind.app.ai.AiKwaliteitTest" "-Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true"
```
Uitslag in Logcat onder `DocuMindKwaliteit`.
