# Contributing to DocuMind

**English** · [Nederlands](CONTRIBUTING.nl.md)

Thanks for wanting to help! DocuMind is an offline Android app in English and Dutch.

## Ground rules
- **Offline and private:** no Google Play services, Firebase, cloud APIs, ads, trackers or required accounts. Documents never leave the phone.
- **License:** contributions fall under the GPL-3.0 (see `LICENSE`). Only reuse code or files with a compatible license (GPL-3.0, Apache-2.0, MIT, BSD, CC0) and credit the source in `docs/LICENTIES.md`.
- **New library?** Open an issue first: which license, is it maintained, does it work on Android 16+.
- **No large files or personal data:** no models (`*.litertlm`, `*.tflite`, `*.gguf`), APKs, keys, your own PDFs, names, paths or serial numbers. Test data must be public (see `testdata/BRONNEN.md`).
- **Language:** texts on screen are in English (`res/values`) and Dutch (`res/values-nl`); add every new text to both. The code and the notes in `docs/` are in Dutch, like the existing code. The README and this page exist in English and Dutch; change both. Issues and pull requests are welcome in English or Dutch.

## Finding your way
One app module in `app/src/main/java/nl/documind/app`: `invoer` turns files into PDF, `pdf` and `ocr` read the text, `data` stores and searches it, `rag` picks passages for the AI, `ai` runs the models, `study` holds the flashcards, `work` does the background work and `ui` the screens. `PROJECT_STATUS.md` (Dutch) lists what was done and why.

## Building
You need Windows, Android Studio (with its own JDK) and the Android SDK (API 37.1). Get the voices first, then build and test:
```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
powershell -ExecutionPolicy Bypass -File scripts\haal-stem.ps1
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug
```
`.\gradlew.bat installRelease` puts the fast version for daily use on a connected phone.

**Do you already use the downloaded app?** Your own build has a different signature, so Android refuses to install it over the download. Removing the app first deletes all documents in DocuMind. Use another phone for testing.

Tests on the phone (the app stays installed):
```powershell
.\gradlew.bat connectedDebugAndroidTest "-Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true"
```
Keep that flag and the quotes. Without the flag, Gradle removes the app afterwards, with all documents and models.

AI quality test (only by hand, takes minutes, needs the AI model and the Omgevingsbesluit on the phone, a Dutch law from `testdata/`; results in Logcat under `DocuMindKwaliteit`):
```powershell
.\gradlew.bat connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.ai=1" "-Pandroid.testInstrumentationRunnerArguments.class=nl.documind.app.ai.AiKwaliteitTest" "-Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true"
```

## Scripts
For PowerShell 5.1 and 7:
```powershell
powershell -ExecutionPolicy Bypass -File scripts\build.ps1           # build + unit tests + lint
powershell -ExecutionPolicy Bypass -File scripts\installeer-app.ps1  # put the APK on the phone
powershell -ExecutionPolicy Bypass -File scripts\test-alles.ps1      # everything + tests on the phone
powershell -ExecutionPolicy Bypass -File scripts\backup.ps1          # zip to ..\backups
. .\scripts\ui-hulp.ps1                                               # Tik/Teksten/Foto: control the app via adb
```
More than one device connected (an emulator, for example)? Set `$env:ANDROID_SERIAL='<serial number>'` first; `adb devices` shows the number. Otherwise `installeer-app.ps1` picks the real device.

Setting up a test phone step by step is described in the [Dutch version](CONTRIBUTING.nl.md#testtelefoon-inrichten-bijv-na-een-reset).

## Pull requests
- One subject per pull request, with a short explanation and how you tested it (device and Android version).
- `main` must always build; unit tests and lint must pass.
- Commit messages: a short description, in Dutch or English. (`faseN:` in the history is the maintainer's own numbering; you don't need it.)
