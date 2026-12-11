# Bijdragen aan DocuMind

Leuk dat je wilt helpen! DocuMind is een offline Android-app met een Nederlandse interface.

## Spelregels
- **Offline en privé:** geen Google Play-services, Firebase, cloud-API's, advertenties, trackers of verplichte accounts. Documenten verlaten de telefoon nooit.
- **Licentie:** bijdragen vallen onder de GPL-3.0 (zie `LICENSE`). Neem alleen code of bestanden over met een licentie die daarbij past (GPL-3.0, Apache-2.0, MIT, BSD, CC0) en vermeld de bron in `docs/LICENTIES.md`.
- **Nieuwe bibliotheek?** Open eerst een issue: welke licentie, wordt hij onderhouden, werkt hij op Android 16+.
- **Geen grote bestanden of persoonsgegevens:** geen modellen (`*.litertlm`, `*.tflite`, `*.gguf`), APK's, sleutels, eigen PDF's, namen, paden of serienummers. Testdata alleen openbaar (zie `testdata/BRONNEN.md`).
- Taal: interface en documentatie in het Nederlands; code in het Nederlands zoals de bestaande code.

## Bouwen
Android Studio (met JDK uit Studio) en de Android SDK (API 37.1). Haal eerst de voorleesstem op, dan bouwen en testen:
```powershell
.\scripts\haal-stem.ps1
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug
```
Telefoontests (de app blijft geïnstalleerd):
```powershell
.\gradlew.bat connectedDebugAndroidTest -Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true
```

## Pull requests
- Eén onderwerp per pull request, met een korte uitleg en hoe je het getest hebt (welk toestel/Android-versie).
- `main` moet altijd bouwen; unit tests en lint moeten slagen.
- Commitberichten: `faseN: korte omschrijving` of gewoon een korte omschrijving in het Nederlands.
