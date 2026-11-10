# PROJECT_STATUS – DocuMind

Laatst bijgewerkt: 11-11-2026 · Modus: BUILD · Werkomgeving vanaf fase 2: **Claude Code**

## Kernbeslissingen
- Kotlin + Jetpack Compose (Material 3), MVVM, één app-module, handmatige DI (`AppContainer`)
- `minSdk 36`; compile/target volgens de actuele Android Studio-standaard
- Package/applicationId: `nl.documind.app`
- PDF: ingebouwde `PdfRenderer` (API 35+); OCR: ML Kit **gebundeld** (toestel heeft microG, geen Play-services)
- AI: LiteRT-LM + Gemma 4 E2B (model los importeren, nooit in de APK of Git)
- Opslag: Room (+FTS), DataStore, app-privé bestanden; achtergrondtaken via WorkManager
- Werkmap: `%USERPROFILE%\Desktop\app` · project (vanaf fase 2): `...\Desktop\app\DocuMind` · GitHub-repo `DocuMind` (privé)
- Scripts: `DocuMind\scripts\` (01–04 = installatie fase 1)
- Details: `docs/ANALYSE.md`

## Omgeving
- Pc: Windows 11 Home (build 26300), i7-1165G7 (8 threads), 15,7 GB RAM, 295 GB vrij op C:, PowerShell 5.1, winget 1.29
- Telefoon: Galaxy S22+ SM-S906B, LineageOS for microG 23.2 (Android 16), ADB-serienummer <serienummer>
- ADB 1.0.41 al aanwezig en in PATH (losse platform-tools)

## Fases
- [x] 1 Ontwikkelomgeving (alleen 1.7 open, optioneel vóór fase 5)
- [ ] 2 Projectbasis ← **bezig**, in Claude Code (plan in `CLAUDE.md`)
- [ ] 3 Documentbeheer
- [ ] 4 Documentverwerking
- [ ] 5 Lokale AI
- [ ] 6 Studiefuncties
- [ ] 7 Optimalisatie
- [ ] 8 Eindproduct

## Fase 1 – stappen
- [x] 1.1 Inventarisatie (`01-check-omgeving.ps1`)
- [x] 1.2 Git 2.56, gh 2.103, PowerShell 7.6, Android Studio 2026.2.2 (JBR = JDK 25), lange paden aan
- [x] 1.3 Setup Wizard (Standard) + Command-line Tools
- [x] 1.4 platforms;android-36, ANDROID_HOME, JAVA_HOME (= Studio-JBR), PATH (back-up in Desktop\app)
- [x] 1.5 Telefoon via SDK-ADB verbonden (andere ADB-kopieën van winget/scrcpy: zelfde versie 1.0.41, geen conflict)
- [x] 1.6 Git + gh: ingelogd als `notoriouzz`, noreply-e-mail, branch `main`, autocrlf, longpaths; Build-Tools 36.0.0 aanwezig
- [ ] 1.7 AI-snelheidstest op de telefoon (AI Edge Gallery + Gemma 4 E2B) — optioneel, vóór fase 5
- [x] 1.8 `CLAUDE.md` gemaakt; project via wizard + overstap naar Claude Code

## Fase 2 – stappen
- [x] 2.1 Wizard-project gebouwd (AGP 9.5.1, Gradle 9.6.0, Kotlin 2.2.10, compileSdk/targetSdk 37, minSdk 36); debug-APK (28 MB) geïnstalleerd en gestart op de S22+ ("Hello Android!" zichtbaar). Bevestigd
- [x] 2.2 `.gitignore`, `.gitattributes`, `README.md`; eerste commit `70e3898`; privé-repo https://github.com/notoriouzz/DocuMind (branch `main`)
- [x] 2.3 Thema: eigen palet (blauwgrijs + saliegroen accent), licht/donker, typografie (systeemlettertype, koppen semibold, ruimere regelafstand), venster-achtergrond per modus (geen witte flits), dynamische kleuren standaard uit. Tijdelijk themavoorbeeldscherm. Licht en donker getest op de S22+, bevestigd
- [x] 2.4 Navigation Compose 2.10.2 + kotlinx.serialization 1.9.0 (goedgekeurd). Startscherm met 7 tegels + tandwiel naar Instellingen, placeholderschermen ("komt in fase X") met terugknop, eigen pictogrammen (vector, geen icon-bibliotheek), teksten in `strings.xml`. Getest op de S22+: tegel openen, systeem-terug en terugknop werken, geen crashes. Bevestigd
- [x] 2.5 Pakketten `data`, `pdf`, `ocr`, `ai`, `rag`, `study`, `work` (met uitlegbestand); `AppContainer` + `DefaultAppContainer`, `DocuMindApp` (Application, in manifest); `LlmEngine` + `NoModelEngine`; unit test `NoModelEngineTest`. Build + 3 unit tests OK, app start op de S22+ (0,66 s, geen crashes). Bevestigd
- [x] 2.6 Scripts in `scripts\` (UTF-8 met BOM, PS 5.1 + 7): `_hulp.ps1` (gedeeld), `build.ps1` (build + unit tests + lint, `-ZonderLint`), `installeer-app.ps1` (`-Ja`), `test-alles.ps1` (build + installeren + starttest, `-Ja`), `backup.ps1` (zip naar `Desktop\app\backups`, `-Ja`, `-Doelmap`). Getest: build (PS 5.1), test-alles -Ja (PS 5.1, alles OK), backup -Ja (PS 7, testmap). Bevestigd; J/N-vragen interactief nog niet getest (meenemen in 2.7)
- [ ] 2.7 Test + tag `v0.2.0`

## Bekende problemen
- `03-configureer-sdk.ps1` kon `sdkmanager --list` niet lezen (Build-Tools-versie onbekend); niet blokkerend, AGP downloadt Build-Tools zelf
- Claude Code-sessie zag `JAVA_HOME` niet (app gestart vóór het instellen). Opgelost door het per commando mee te geven; na herstart van de Claude-app niet meer nodig
- Kotlin-daemon start niet (Kotlin 2.2.10 + JDK 25); Gradle compileert dan zonder daemon. Niet blokkerend, wel trager. Later bekijken (Kotlin-versie bijwerken = overleg)
- Lint: 0 fouten, 10 waarschuwingen: 9× nieuwere versie beschikbaar (o.a. Kotlin 2.4.21, Compose BOM 2026.09.00, core-ktx, activity-compose), 1× overbodig `android:label` op de activity in het manifest. Bijwerken = overleg, voorstel: in één aparte stap

## Volgende taak
Fase 2, stap 2.7: eindtest op de telefoon (incl. J/N-vragen van de scripts), status bijwerken, tag `v0.2.0`.

## Aandachtspunten
- `git user.name` staat op "DocuMind" (zelf gekozen); aanpassen kan met `git config --global user.name "..."`
