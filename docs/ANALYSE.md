# DocuMind – Projectanalyse (fase 0)

Versie 1.0 · 10-11-2026

> **Historisch document.** Dit is de analyse van vóór de bouw. Daarna is veel anders besloten: tekstherkenning met Tesseract in plaats van ML Kit, geen mindmap, geen flashcards door de AI, geen reservekopie-functie, FSRS in plaats van SM-2, SDK 37.1. Wat nu geldt staat in `CLAUDE.md` en `PROJECT_STATUS.md`.

## 1. Technische haalbaarheid

| Onderdeel | Offline + gratis? | Aanpak |
|---|---|---|
| PDF importeren/bekijken | Ja | Storage Access Framework + ingebouwde `PdfRenderer` (Android 15+), geen externe bibliotheek nodig |
| Tekst uitlezen + zoeken | Ja | `PdfRenderer.Page.getTextContents()` / `searchText()` + Room FTS-zoekindex |
| OCR gescande PDF's | Ja | ML Kit Text Recognition v2, **gebundelde variant** (model zit in de APK, geen Google Play-services nodig). Reserve: Tesseract (tesseract4android, Apache-2.0) |
| Hoofdstukstructuur | Gedeeltelijk | Heuristiek (koppen, "Hoofdstuk", "Artikel x", "§") + optioneel PDF-bladwijzers. Nooit 100% betrouwbaar |
| AI-chat + RAG | Ja, maar traag | LiteRT-LM (Kotlin-API stabiel) + klein open model (Gemma 4 E2B). Ophalen via FTS, later embeddings |
| Samenvatting heel document | Ja, langzaam | Map-reduce per hoofdstuk op de achtergrond (WorkManager). 300 pagina's kan 30+ minuten duren |
| Mindmap / flashcards / quiz | Ja | Model levert JSON, Compose tekent het; herhaalsysteem (SM-2) in gewone Kotlin |
| Bibliotheek, mappen, tags | Ja | Room-database, volledig lokaal |

**Conclusie:** alles is offline en zonder kosten haalbaar. De beperkende factor is de snelheid en kwaliteit van een lokaal model op de telefoon, niet de techniek. Alle niet-AI-functies werken los van het model.

## 2. Android 16-compatibiliteit

- `minSdk = 36` is prima: LineageOS for microG 23.2 is Android 16. De app draait daardoor niet op toestellen met een oudere Android-versie. Dat is een bewuste keuze en voor sideloaden op je eigen telefoon geen probleem.
- `compileSdk`/`targetSdk`: de waarde die de actuele Android Studio standaard voorstelt (36 of hoger). `minSdk` blijft 36.
- Voordelen van 36 als minimum: moderne PDF-API's zonder compatibiliteitsbibliotheken, geen code voor oude versies.
- Aandachtspunten: edge-to-edge is verplicht (we bouwen daar direct op), predictive back, en native bibliotheken moeten 16 KB-pagina's ondersteunen (LiteRT-LM en ML Kit doen dat).

## 3. Samsung Galaxy S22+ (SM-S906B, Exynos 2200)

| Aspect | Gevolg voor DocuMind |
|---|---|
| 8 GB RAM | Een model van ~2,5 GB (Gemma 4 E2B) past. Grotere modellen (4B+) zijn krap naast systeem en app → standaard E2B |
| CPU (1×X2, 3×A710, 4×A510) | CPU-inferentie is bruikbaar; verwachte snelheid moet gemeten worden (fase 1, stap 1.7) |
| GPU Xclipse 920 (AMD) | Of LiteRT-LM de GPU hier versnelt is onzeker → testen. We gaan uit van CPU, GPU is een bonus |
| Warmte | De Exynos 2200 vertraagt bij langdurige belasting → lange taken in delen, met voortgang en pauzeren |
| Opslag | Model 2,5–4 GB + documenten; app controleert vrije ruimte vóór import |
| LineageOS for microG | Geschikt: ADB, sideloaden en debuggen werken. **Geen Google Play-services** → alleen gebundelde ML Kit, geen Firebase, geen Play-afhankelijkheden |
| Nightly-updates | Kunnen gedrag veranderen → bij tests het LineageOS-buildnummer noteren |

## 4. Architectuur

Eén app-module met strikte pakketscheiding: eenvoudig voor een beginner, later te splitsen.

```
app/src/main/java/nl/documind/app/
├─ ui/          theme, gedeelde componenten, schermen per functie
├─ navigation/  Navigation Compose-routes
├─ data/        Room (entities, DAO's, FTS), repositories, opslag (SAF + app-privé map)
├─ pdf/         renderen, tekst per pagina, structuurherkenning
├─ ocr/         ML Kit-wrapper
├─ ai/          LlmEngine-interface, LiteRtLmEngine, NoModelEngine
├─ rag/         chunking (met paginanummer), retrieval, promptopbouw, bronverwijzingen
├─ study/       samenvatting, mindmap, flashcards (SM-2), quiz
└─ work/        WorkManager-taken (import, OCR, indexeren, genereren)
```

Lagen: Compose-scherm → ViewModel (StateFlow) → Repository → Room / bestanden / engines. Afhankelijkheden koppelen we met handmatige DI (`AppContainer`), wat eenvoudiger te begrijpen is dan Hilt.

**Verwerkingsketen:** PDF importeren → kopie in app-privé opslag → worker: tekst per pagina (lege pagina → OCR) → stukken van ~400 woorden met paginanummer → Room + FTS-index → (later) embeddings.

**Zonder model:** `NoModelEngine` schakelt AI-knoppen uit met uitleg. Documenten, zoeken, bibliotheek en handmatige flashcards blijven werken.

**Modelbeheer:** het model zit niet in de APK. Je downloadt een `.litertlm`-bestand (Hugging Face) en importeert het in de app via Instellingen. Het model wordt nooit naar GitHub geüpload.

| Techniek | Licentie / kosten |
|---|---|
| Kotlin, Jetpack Compose (Material 3), Navigation Compose, Room, WorkManager, DataStore, Coroutines, kotlinx.serialization | Apache-2.0, gratis |
| PdfRenderer | Onderdeel van Android |
| ML Kit Text Recognition (gebundeld) | Gratis, offline, gesloten broncode. Volledig open alternatief: Tesseract |
| LiteRT-LM | Apache-2.0 |
| Gemma 4 E2B | Gratis, Gemma-gebruiksvoorwaarden. Alternatieven: Qwen (Apache-2.0), Phi (MIT), mits in LiteRT-formaat beschikbaar |
| Mindmap | Eigen Compose Canvas-component |

## 5. Benodigde programma's

| Programma | Waarom | Installatie | Admin |
|---|---|---|---|
| winget | Installeert de rest | Standaard in Windows 11 | – |
| Android Studio (stabiel) | Ontwikkelomgeving; bevat JDK (JBR) | winget `Google.AndroidStudio` | Ja (UAC) |
| SDK Platform 36, Build-Tools, Platform-Tools (ADB), Command-line Tools | Bouwen en installeren | SDK Manager / script | Nee |
| JDK | Komt mee met Android Studio; `JAVA_HOME` wijst daarheen | – | Nee |
| Gradle, Kotlin | Komen via de Gradle Wrapper in het project | – | Nee |
| Git | Versiebeheer | winget `Git.Git` | Ja (UAC) |
| GitHub CLI | Repo aanmaken, inloggen, automatiseren | winget `GitHub.cli` | Ja (UAC) |
| PowerShell 7 | Aanbevolen; scripts blijven ook in 5.1 werken | winget `Microsoft.PowerShell` | Ja (UAC) |
| GitHub-account | Online opslag broncode | Handmatig, gratis | – |
| Telefoon | Ontwikkelaarsopties + USB- of draadloze foutopsporing | Handmatig | – |

Schijfruimte: reken op 25–35 GB (Studio, SDK, Gradle-cache, model). Projectmap: `C:\Dev\DocuMind`, niet in OneDrive en zonder spaties.

## 6. Installatieplan (fase 1)

| Stap | Wat | Script |
|---|---|---|
| 1.1 | Inventarisatie, verandert niets | `01-check-omgeving.ps1` |
| 1.2 | Ontbrekende tools installeren (vraagt per programma om bevestiging) | `02-installeer-tools.ps1` |
| 1.3 | Android Studio Setup Wizard + SDK Manager (handmatig, met uitleg) | – |
| 1.4 | SDK-onderdelen + `ANDROID_HOME`/`JAVA_HOME`/`PATH` op gebruikersniveau | `03-configureer-sdk.ps1` |
| 1.5 | Telefoon: ontwikkelaarsopties, foutopsporing, ADB-test | `04-check-adb.ps1` |
| 1.6 | Git-configuratie, GitHub-login (browser), repository aanmaken | `05-configureer-git.ps1` |
| 1.7 | AI-test: Google AI Edge Gallery + Gemma 4 E2B op de telefoon, snelheid meten (beslismoment voor fase 5) | – |

Later in `scripts/`: `build.ps1` (build + unit tests + lint), `installeer-app.ps1` (`adb install -r`), `test-alles.ps1`, `backup.ps1` (zip zonder build-mappen).

## 7. Versiebeheer

- Repository `DocuMind` op GitHub; sinds 12-12-2026 open source (GPL-3.0).
- `main` bevat altijd een werkende versie. Vanaf fase 3 werken we met featurebranches (`feature/pdf-import`) en voegen we die na een geslaagde test samen.
- Na iedere afgeronde stap een commit (`fase2: startscherm en navigatie`); per fase een tag (`v0.2.0`). APK's komen als bijlage bij een GitHub Release, niet in de repo.
- Werkwijze: ik laat `git status` en een samenvatting van de wijzigingen zien → jij bevestigt → commit → push.
- `.gitignore` sluit uit: `build/`, `.gradle/`, `local.properties`, `*.apk`, `*.aab`, `*.jks`, `*.keystore`, `*.litertlm`, `*.task`, `*.tflite`, `*.gguf`, `testdata/prive/`.
- De release-keystore (handtekening van de app) gaat nooit naar GitHub. Maak er een aparte back-up van: raak je hem kwijt, dan kun je de app niet meer bijwerken zonder hem eerst te verwijderen.
- Testbestanden: alleen openbare teksten, zoals wetteksten van wetten.overheid.nl (wetten vallen in Nederland niet onder het auteursrecht). Geen persoonlijke documenten.

## 8. Planning

Uitgangspunt: 6–8 uur per week. Schatting; we stellen bij na fase 2.

| Fase | Weken | Resultaat |
|---|---|---|
| 1 Ontwikkelomgeving | 1 | Alles geïnstalleerd, telefoon via ADB, AI-snelheid gemeten |
| 2 Projectbasis | 2 | Startscherm, navigatie, thema, eerste APK op de telefoon |
| 3 Documentbeheer | 2–3 | Import, viewer, opslag, bibliotheek |
| 4 Documentverwerking | 2–3 | Tekst, OCR, structuur, zoeken → **eerste bruikbare versie (± week 9)** |
| 5 Lokale AI | 3–5 | Model laden, chat, RAG met paginaverwijzingen |
| 6 Studiefuncties | 4–6 | Samenvatting, mindmap, flashcards, quiz, voortgang |
| 7 Optimalisatie | 2 | Snelheid, geheugen, offline- en privacycontrole |
| 8 Eindproduct | 1–2 | Instellingen, back-up/export, release-APK, documentatie |

Totaal: ongeveer 17–24 weken (4–6 maanden).

## 9. Belangrijkste risico's

| Risico | Kans | Impact | Maatregel |
|---|---|---|---|
| Lokaal model te traag op de Exynos 2200 | Middel | Hoog | Meten in stap 1.7; CPU als basis; klein model; korte context; lange taken op de achtergrond |
| Model hallucineert of is zwak in Nederlands juridisch taalgebruik | Middel | Hoog | RAG met bronfragmenten en paginanummers; lage temperatuur; verplicht "niet gevonden in document" |
| Beperkte context van het model | Hoog | Middel | Map-reduce voor samenvattingen; alleen relevante stukken naar het model |
| Lange PDF's (500+ pagina's): verwerkingstijd en geheugen | Hoog | Middel | Pagina voor pagina verwerken, resultaten opslaan, hervatbare taken |
| ML Kit werkt anders zonder Google-services (microG) | Laag | Middel | Gebundelde variant vroeg testen; Tesseract als reserve |
| Hoofdstukherkenning onbetrouwbaar | Hoog | Laag | Terugvallen op paginabereiken; handmatig corrigeren mogelijk |
| Model downloaden: groot bestand, Gemma-voorwaarden accepteren op Hugging Face | Middel | Laag | Downloaden op de pc en importeren via de app |
| Projectomvang te groot voor een beginner | Middel | Hoog | Eerst een bruikbare basis (fase 4), daarna AI; elke fase levert een werkende APK |
| Warmte en batterij bij AI-taken | Middel | Middel | Taken in delen, voortgang tonen, alleen tijdens opladen als optie |
| LineageOS-update verandert gedrag | Laag | Middel | Buildnummer vastleggen; back-up vóór updates |

## 10. Welke Claude-variant

- **Fase 1:** deze chat volstaat (installaties, vensters met handmatige stappen).
- **Vanaf fase 2: Claude Code aanbevolen** (tab *Code* in de Claude desktop-app). Claude Code werkt direct in `C:\Dev\DocuMind`, draait zelf `gradlew`, leest de foutmeldingen en vraagt per actie om toestemming. Dat scheelt veel kopiëren en plakken, en veel tokens. Claude Code zit in de betaalde Pro- en Max-abonnementen.
