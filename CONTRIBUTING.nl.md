# Bijdragen aan DocuMind

[English](CONTRIBUTING.md) · **Nederlands**

Leuk dat je wilt helpen! DocuMind is een offline Android-app in het Nederlands en Engels.

## Spelregels
- **Offline en privé:** geen Google Play-services, Firebase, cloud-API's, advertenties, trackers of verplichte accounts. Documenten verlaten de telefoon nooit.
- **Licentie:** bijdragen vallen onder de GPL-3.0 (zie `LICENSE`). Neem alleen code of bestanden over met een licentie die daarbij past (GPL-3.0, Apache-2.0, MIT, BSD, CC0) en vermeld de bron in `docs/LICENTIES.md`.
- **Nieuwe bibliotheek?** Open eerst een issue: welke licentie, wordt hij onderhouden, werkt hij op Android 16+.
- **Geen grote bestanden of persoonsgegevens:** geen modellen (`*.litertlm`, `*.tflite`, `*.gguf`), APK's, sleutels, eigen PDF's, namen, paden of serienummers. Testdata alleen openbaar (zie `testdata/BRONNEN.md`).
- **Taal:** de teksten op het scherm staan in het Engels (`res/values`) en het Nederlands (`res/values-nl`); zet elke nieuwe tekst in allebei. De code en de documentatie in `docs/` zijn Nederlands, zoals de bestaande code. De README en deze pagina bestaan in het Engels en het Nederlands; pas ze allebei aan. Issues en pull requests mogen in het Engels of Nederlands.

## Bouwen
Android Studio (met JDK uit Studio) en de Android SDK (API 37.1). Haal eerst de voorleesstem op, dan bouwen en testen:
```powershell
.\scripts\haal-stem.ps1
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug
```
`.\gradlew.bat installRelease` zet de snelle versie voor dagelijks gebruik op een aangesloten telefoon.

Telefoontests (de app blijft geïnstalleerd):
```powershell
.\gradlew.bat connectedDebugAndroidTest "-Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true"
```
Laat die vlag en de aanhalingstekens staan: zonder de vlag verwijdert Gradle na afloop de app met alle documenten en modellen.

AI-kwaliteitstest (alleen handmatig, duurt minuten, met het model en het Omgevingsbesluit op de telefoon; uitslag in Logcat onder `DocuMindKwaliteit`):
```powershell
.\gradlew.bat connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.ai=1" "-Pandroid.testInstrumentationRunnerArguments.class=nl.documind.app.ai.AiKwaliteitTest" "-Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true"
```

## Scripts
Voor PowerShell 5.1 en 7:
```powershell
powershell -ExecutionPolicy Bypass -File scripts\build.ps1           # bouwen + unit tests + lint
powershell -ExecutionPolicy Bypass -File scripts\installeer-app.ps1  # APK op de telefoon zetten
powershell -ExecutionPolicy Bypass -File scripts\test-alles.ps1      # alles + tests op de telefoon
powershell -ExecutionPolicy Bypass -File scripts\backup.ps1          # zip naar ..\backups
. .\scripts\ui-hulp.ps1                                               # Tik/Teksten/Foto: app bedienen via adb
```
Zijn er meer toestellen verbonden (bijv. een emulator)? Zet dan eerst `$env:ANDROID_SERIAL='<serienummer>'` (het nummer zie je met `adb devices`); `installeer-app.ps1` kiest anders zelf het echte toestel.

## Testtelefoon inrichten (bijv. na een reset)
1. Op de telefoon: Ontwikkelaarsopties → **USB-foutopsporing** aan, kabel erin, "Toestaan" tikken.
2. App installeren en testen met `scripts\test-alles.ps1`.
3. Modellen erop zetten: importeren in de app (zie [README](README.nl.md#ai-toevoegen-optioneel)) of via USB, hier vanuit de map `Desktop\app\modellen`:
   ```powershell
   adb push $env:USERPROFILE\Desktop\app\modellen\gemma-4-E2B-it.litertlm /data/local/tmp/m.litertlm
   adb shell "run-as nl.documind.app sh -c 'mkdir -p no_backup/model && cp /data/local/tmp/m.litertlm no_backup/model/model.litertlm'"
   adb shell rm /data/local/tmp/m.litertlm
   adb push $env:USERPROFILE\Desktop\app\modellen\embeddinggemma-2-text-270m.litertlm /data/local/tmp/z.litertlm
   adb shell "run-as nl.documind.app sh -c 'cp /data/local/tmp/z.litertlm no_backup/model/zoekmodel.litertlm'"
   adb shell rm /data/local/tmp/z.litertlm
   ```
4. Voorlezen: de stem zit in de app als je `scripts\haal-stem.ps1` vóór het bouwen hebt uitgevoerd. Zonder stem gebruikt de app het voorleesprogramma van Android, bijvoorbeeld SherpaTTS via F-Droid met de stem **nl_NL-alex-medium**.
5. Testdocumenten staan in `testdata\` (zie `testdata/BRONNEN.md`); kopieer ze naar Downloads en importeer ze in de app.

## Pull requests
- Eén onderwerp per pull request, met een korte uitleg en hoe je het getest hebt (welk toestel/Android-versie).
- `main` moet altijd bouwen; unit tests en lint moeten slagen.
- Commitberichten: `faseN: korte omschrijving` of gewoon een korte omschrijving in het Nederlands.
