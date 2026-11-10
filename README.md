# DocuMind

Offline Android-app voor documentanalyse en studiemateriaal: PDF's importeren, doorzoeken, en met een lokaal AI-model samenvattingen, mindmaps, flashcards en quizzen maken. Alles draait op de telefoon, zonder cloud of account.

## Status
In ontwikkeling (fase 2: projectbasis). Zie `PROJECT_STATUS.md` en `docs/ANALYSE.md`.

## Techniek
Kotlin, Jetpack Compose (Material 3), Room, WorkManager, PdfRenderer, ML Kit (gebundeld), LiteRT-LM. Minimaal Android 16 (API 36).

## Bouwen en installeren
```powershell
.\gradlew.bat assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

## Let op
Het AI-model zit niet in deze repository en niet in de APK. Je importeert het zelf in de app.
