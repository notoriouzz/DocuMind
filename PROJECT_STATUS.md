# PROJECT_STATUS – DocuMind

Laatst bijgewerkt: 11-11-2026 · Modus: BUILD · Werkomgeving vanaf fase 2: **Claude Code**

## Kernbeslissingen
- Kotlin + Jetpack Compose (Material 3), MVVM, één app-module, handmatige DI (`AppContainer`)
- `minSdk 36`; compile/target volgens de actuele Android Studio-standaard
- Package/applicationId: `nl.documind.app`
- PDF: ingebouwde `PdfRenderer` (API 35+); OCR: Tesseract4Android (besluit 11-11-2026, ML Kit afgewezen)
- AI: LiteRT-LM + Gemma 4 E2B (model los importeren, nooit in de APK of Git)
- Opslag: Room (+FTS), DataStore, app-privé bestanden; achtergrondtaken via WorkManager
- Werkmap: `%USERPROFILE%\Desktop\app` · project (vanaf fase 2): `...\Desktop\app\DocuMind` · GitHub-repo `DocuMind` (privé)
- Scripts: `DocuMind\scripts\` (01–04 = installatie fase 1; `build`, `installeer-app`, `test-alles`, `backup` = dagelijks gebruik)
- Details: `docs/ANALYSE.md`

## Omgeving
- Pc: Windows 11 Home (build 26300), i7-1165G7 (8 threads), 15,7 GB RAM, 295 GB vrij op C:, PowerShell 5.1, winget 1.29
- Telefoon: Galaxy S22+ SM-S906B, LineageOS for microG 23.2 (Android 16), ADB-serienummer <serienummer>
- ADB 1.0.41 al aanwezig en in PATH (losse platform-tools)

## Fases
- [x] 1 Ontwikkelomgeving (alleen 1.7 open, optioneel vóór fase 5)
- [x] 2 Projectbasis (tag `v0.2.0`, 11-11-2026)
- [x] 3 Documentbeheer (tag `v0.3.0`, 11-11-2026)
- [x] 4 Documentverwerking (tag `v0.4.0`, 11-11-2026)
- [x] 4b Lezen, luisteren, delen, gamificatie (tag `v0.5.0`, 11-11-2026)
- [ ] 5 Lokale AI ← **volgende**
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
- [x] 2.6 Scripts in `scripts\` (UTF-8 met BOM, PS 5.1 + 7): `_hulp.ps1` (gedeeld), `build.ps1` (build + unit tests + lint, `-ZonderLint`), `installeer-app.ps1` (`-Ja`), `test-alles.ps1` (build + installeren + starttest, `-Ja`), `backup.ps1` (zip naar `Desktop\app\backups`, `-Ja`, `-Doelmap`). Getest: build (PS 5.1), test-alles -Ja (PS 5.1, alles OK), backup -Ja (PS 7, testmap). Bevestigd
- [x] 2.7 Eindtest: `test-alles.ps1 -Ja` OK (build, 3 unit tests, lint 0 fouten, installeren, starttest); app-versie 0.2.0 (versionCode 2) op de S22+; alle 8 schermen openen en terug (knop + gebaar) OK, geen crashes; J/N-vragen van `installeer-app.ps1` door Tartaruzz getest in PS 5.1 (N en J). Bugfix: `$model?` → `${model}?` in de vraag. Tag `v0.2.0`

## Fase 3 – stappen (plan in `CLAUDE.md`; zelfstandig, commit + push per stap)
- [x] 3.1 Logo: adaptief pictogram (document met mindmap, blauwgrijs + saliegroen), monochrome laag voor themapictogrammen, `docs/logo.svg`; 12 ongebruikte wizard-.webp's verwijderd. Gecontroleerd in het app-overzicht van de S22+, goedgekeurd
- [x] 3.0 Kotlin 2.2.10 → 2.4.21 (via `buildscript`-classpath, want AGP 9 heeft Kotlin ingebouwd), Compose BOM 2026.09.00, core-ktx 1.19.1, activity-compose 1.13.0, lifecycle 2.11.0, kotlinx.serialization 1.12.0, test-libs; overbodig activity-label weg. Lint 0 waarschuwingen, Kotlin-daemon-melding weg. test-alles + alle schermen OK. (Gradle 9.6.0 gelaten; 9.9.1 bestaat, niet nodig)
- [x] 3.2 Room 2.8.5 + KSP 2.3.13, DataStore 1.3.0, lifecycle-viewmodel/runtime-compose 2.11.0. Database `documind.db` v1: `documenten` (unieke SHA-256-hash, leespositie, favoriet, map), `mappen`, `tags`, `document_tags`; schema in `app/schemas/`. `DocumentRepository`, `InstellingenRepository` (thema, dynamische kleuren) in `AppContainer`. 5 databasetests op de telefoon (in-memory) OK; `test-alles.ps1` draait nu ook de telefoontests (app blijft geïnstalleerd)
- [x] 3.3 PDF importeren: Android-bestandskiezer (alleen PDF, meerdere tegelijk) → kopie + SHA-256 → dubbele check → `PdfRenderer`-controle (beveiligd/onleesbaar) → `files/documenten/<hash>.pdf` → database. Vrije-ruimtecheck via StorageManager (50 MB reserve). Documentenscherm met importknop, voortgang, melding en eenvoudige lijst. Getest: 4 importtests op de telefoon + echte bestandskiezer (2 tegelijk, dubbele herkend, juiste eigenaar van bestanden). Test-PDF's (zelf gemaakt) in `testdata/`
- [x] 3.4 Documentenscherm: miniatuur pagina 1 (geheugen + PNG-cache, max. 2 tegelijk tekenen), titel/pagina's/grootte/datum, sorteren (nieuwste, titel NL-alfabetisch, laatst geopend; keuze bewaard in DataStore), hernoemen (naam voorgeselecteerd, toetsenbord direct open), verwijderen met bevestiging (database + PDF + miniatuur). Getest op de S22+ + 3 sorteertests
- [x] 3.5 PDF-viewer (`PdfLezer` met slot, LRU-cache max 96 MB, alleen zichtbare pagina's): verticaal scrollen, knijp-zoom 1–4× + schuiven, dubbeltik 2×/terug, scherper tekenen vanaf 1,5×, paginateller (pagina in het midden) met "ga naar pagina", leespositie + "laatst geopend" bewaard. Getest op de S22+: openen, scrollen, verder lezen, ga-naar 3 en 12; knijp-zoom en dubbeltik door Tartaruzz getest
- [x] 3.6 Bibliotheek: zoeken op titel (alle woorden, zonder hoofdletter-/accentverschil), filters Alles/Favorieten/map/tag, beheren (map maken/hernoemen/verwijderen, tag verwijderen; documenten blijven), mapnamen uniek zonder hoofdletterverschil (melding in het venster). Gedeelde `DocumentKaart` (ster, ▸ map, #tags; menu: favoriet, naar map/nieuwe map, tags, hernoemen, verwijderen) op Documenten + Bibliotheek. 15 unit tests, 12 telefoontests; op de S22+ getest
- [x] 3.7 Instellingen (DataStore): thema systeem/licht/donker (ook statusbalk-iconen), dynamische kleuren, opslag (aantal + grootte documenten, miniatuur-cache met "Wissen"), AI-model-vak (fase 5), versie. Getest op de S22+ (licht, donker, dynamisch, wissen + opnieuw maken); teruggezet op standaard
- [x] 3.8 Eindtest, versie 0.3.0 (versionCode 3), tag `v0.3.0`
  - [x] Stresstest 600 pagina's (zelf gemaakt): import 3 s, viewer open < 1 s (paginamaten nu op de achtergrond), ga-naar 500 en snel scrollen OK, geen crash
  - [x] Echte wetteksten (Staatsblad; wetten.overheid.nl biedt alleen RTF): Omgevingsbesluit (417 p., 1,7 MB) en Aanvullingsbesluit (2087 p., 12,8 MB) samen geïmporteerd in < 3 s, ga-naar 250 / 1252 en scrollen OK, tekst scherp, geen crash. Bronnen in `testdata/BRONNEN.md`
  - [x] Knijp-zoom en dubbeltik: door Tartaruzz getest, werkt
- [x] 3.9 Wensen Tartaruzz (na v0.3.0): pictogram per onderdeel op het startscherm (gekleurd vlak, alleen titel, geen beschrijving), DocuMind-logo naast de titel, Documenten als kaarten óf lijst met kolommen Naam/Pagina's/Grootte/Toegevoegd op (keuze bewaard), meerdere selecteren (lang drukken → groen bolletje, terug-gebaar stopt) en samen verwijderen via prullenbak, hoge aanhalingstekens “…”, verwijdervraag zonder "kan niet ongedaan". Getest op de S22+

## Bekende problemen
- `03-configureer-sdk.ps1` kon `sdkmanager --list` niet lezen (Build-Tools-versie onbekend); niet blokkerend, AGP downloadt Build-Tools zelf
- Claude Code-sessie zag `JAVA_HOME` niet (app gestart vóór het instellen). Opgelost door het per commando mee te geven; na herstart van de Claude-app niet meer nodig
- ~~Kotlin-daemon start niet~~ en ~~10 lint-waarschuwingen~~: opgelost in stap 3.0
- Geheugen viewer bij grote PDF's: ± 330–460 MB (PSS), waarvan veel grafisch geheugen. Werkt, maar verbeteren in fase 7 (belangrijk naast het AI-model van ± 2,5 GB)
- Automatisch draaien op de telefoon staat uit; mogelijk door een testcommando van Claude op 11-11-2026. Tartaruzz zet het zelf terug als het aan stond

## Fase 4 – stappen (plan in `CLAUDE.md`)
- [x] 4.0 Besluit Tartaruzz 11-11-2026: OCR = Tesseract4Android (geen ML Kit), WorkManager goedgekeurd, melding tijdens lang verwerken
- [x] 4.1 Tabel `paginas` (tekst per pagina, bron PDF/OCR/LEEG) + `verwerkStatus`/`verwerktePaginas` per document; database v2 via Room-AutoMigration (Room-Gradle-plugin, schema 2.json). `DocumentVerwerker`: `PdfRenderer.Page.getTextContents()`, blokken van 25, hervat, lege pagina → LEEG. Tests: migratie v1→v2 (gegevens behouden), tekst lezen + hervatten (15 telefoontests OK). Migratie op de S22+ gecontroleerd (2 wetteksten behouden, status WACHT)
- [x] 4.2 WorkManager 2.12.0: `TekstLeesWorker` (voorgronddienst dataSync + stille melding met voortgang), start bij app-start en na import (APPEND_OR_REPLACE), slaat FOUT over; voortgang + "Opnieuw proberen" in kaart- en lijstweergave; toestemming meldingen gevraagd bij importeren. Op de S22+: beide wetteksten (2504 pagina's) in < 15 s gelezen, tekst goed (Afdeling/§/Artikel herkenbaar), 0 lege pagina's. **Nog door Tartaruzz: importeren + toestemming melding**
- [x] 4.3 OCR met Tesseract4Android 4.8.0 (openmp) + `nld.traineddata` (tessdata_fast, 5,8 MB in assets; bij eerste gebruik naar `no_backup/tesseract`). Status OCR na tekst lezen als er lege pagina's zijn; pagina 300 dpi → OCR → bron OCR; hervat; alleen arm64 (APK 45 MB). Test op de telefoon: gescande pagina herkend (≈ 1 s); echte keten via import van `testdata/DocuMind_gescand_2_paginas.pdf`: 2 pagina's in ± 2 s, tekst bijna foutloos. Licenties in `docs/LICENTIES.md`
- [x] 4.4 Zoeken: FTS4 `paginas_fts` (unicode61, zonder accenten), database v3 via handmatige migratie + rebuild; `@Upsert` i.p.v. REPLACE (index blijft kloppen bij OCR). Zoekscherm (via 🔍 in Documenten/Bibliotheek): alle woorden, begin van woord genoeg, resultaten per document met vet fragment. Viewer: opent op treffer, zoekbalk met x/y en vorige/volgende, geel markeren via `searchText`. 20 unit + 22 telefoontests. Op de S22+: "omgevingsvisie" → 47 pagina's, markering zichtbaar
- [x] 4.5 Inhoudsopgave: `KopHerkenner` (Boek/Deel/Hoofdstuk/Titel/Afdeling/§/Artikel aan het begin van een regel; geen wijzigingsopdrachten ":" of lopende tekst ", tweede lid"), naam op volgende regel en afgebroken koppen samengevoegd, hoofdletters → gewone zinsopbouw, inhoudsopgave-pagina's overgeslagen. Tabel `koppen`, database v4 (handmatige migratie, KLAAR → STRUCTUUR). Viewer: paneel "Inhoud" (ingesprongen, huidige gemarkeerd, artikelen aan/uit, zonder koppen blokken van 50 pagina's). `StructuurBouwer.VERSIE`: betere herkenning → alles automatisch opnieuw ingedeeld. Op de S22+: Omgevingsbesluit 165 koppen + 313 artikelen, sprong naar Hoofdstuk 10 = pagina 20
- [x] 4.6 Tabel `stukken`: ± 400 woorden (max. 550), afgebroken bij zinseinde of vóór een nieuwe kop, met pagina van–tot en kop-context ("Hoofdstuk 10 › Afdeling 10.6 › Artikel 10.22"). Omgevingsbesluit 518 stukken, Aanvullingsbesluit 2540. 27 unit + 24 telefoontests
- [x] 4.7 Eindtest: volledige keten (import → tekst → indelen) 600 pagina's in < 1,5 s; gescande PDF via OCR; zoeken over 2500+ pagina's ("Meer dan 300 …" bij te veel treffers); inhoudsopgave; geheugen viewer + zoeken ± 370 MB PSS (fase 7); 27 unit + 24 telefoontests, geen crashes. Versie 0.4.0 (versionCode 4), tag `v0.4.0`

Onderzoek 11-11-2026: ML Kit text-recognition 16.0.1 (gebundeld) trekt `play-services-base/basement/tasks` en `firebase-components/encoders` mee (hulpbibliotheken; de Play-services-app is niet nodig, werkt offline). Botst met de regel "geen Play-services/Firebase" → keuze Tartaruzz. Alternatief: Tesseract4Android 4.8.0 (Apache-2.0, via JitPack) + Nederlands taalbestand in de app. WorkManager 2.12.0 (AndroidX, Apache-2.0).

## Fase 4b – stappen (plan in `CLAUDE.md`; na v0.4.0)
- [x] 4b.1 Voorlezen (`Voorlezer`, Android `TextToSpeech`, nl-NL): vanaf huidige pagina, pagina voor pagina (lege overslaan), viewer scrolt mee, pauze/hervat, snelheid 0,75–2×, balk onderin. Vooraf controle op voorleesprogramma (manifest `<queries>` TTS_SERVICE) + 5 s-vangnet; zonder programma of Nederlandse stem: uitleg + knop naar Android-instellingen. Getest op de S22+: uitleg zonder programma; door Tartaruzz getest met SherpaTTS (Piper nl_NL medium): voorlezen en meescrollen werken. **Meelezen:** zin voor zin uitspreken (`Voorlezer.zinnen`, `onStart`), de gesproken zin wordt lichtblauw gemarkeerd: in de PDF via `PdfLezer.zinVlakken` (zoeken in groepjes van 4 woorden in leesvolgorde, regels samengevoegd), in "Alleen tekst" via `zinBereik` en schuift vanzelf in beeld. Getest op de S22+ (Omgevingsbesluit p. 10)
- [x] 4b.2 Leesmodus (menu ⋮ in de viewer, bewaard in DataStore): paginakleur Normaal/Beige/Nacht via kleurfilter op de PDF (vloeiend doorlopende pagina's), "Alleen tekst" met alinea's, koppen vet en lettergrootte 14–30. Koppen met open haakje/afbreking lopen door (ook in de inhoudsopgave; `StructuurBouwer.VERSIE` 3 → automatisch opnieuw ingedeeld). Paginateller "20 / 417". 33 unit + 24 telefoontests; op de S22+ getest
- [x] 4b.3 Bladwijzers (lintje op de pagina), notities per pagina (maken/bewerken/verwijderen), overzicht met sprong naar pagina, eigen markeerwoorden in 4 kleuren (overal in het document gekleurd via searchText). Database v5 (handmatige migratie + test). 33 unit + 25 telefoontests; op de S22+ getest. Let op: testnotitie, bladwijzer en markeerwoord "omgevingsplan" staan nog in het Omgevingsbesluit (pagina 20)
- [x] 4b.4 Delen via het Android-deelmenu (`ui/Delen.kt`, FileProvider `${applicationId}.bestanden`, alleen `cache/delen/`): PDF delen vanuit het documentmenu (⋮), de viewer (⋮ → PDF delen) en meerdere tegelijk bij selecteren; kopie met leesbare naam ("Titel.pdf"), oude kopieën na 1 uur weg. Bladwijzers + notities als tekst delen vanuit het notitie-overzicht. Getest op de S22+: PDF komt aan (op de telefoon staat alleen de printdienst als ontvanger, dus Android slaat het keuzemenu over), notities tonen het deelmenu. Samenvattingen volgen in fase 6
- [x] 4b.5 Gamificatie (aan/uit in Instellingen, standaard aan; `study/Spel.kt` = regels, `study/GamificatieRepository.kt`, `ui/spel/SpelUi.kt`): XP in Room-tabel `xp` (database v6, AutoMigration 5→6 + test) met unieke sleutel per actie: pagina 4 s in beeld of beluisterd 1 XP (per pagina 1× per dag), bladwijzer 2, markeerwoord 3, notitie 10, document 20 (flashcard 25 / samenvatting 50 klaar voor fase 6). Levels (drempels 0/100/300/600/1000 …), XP-balk in de kop van het startscherm (level, balk, 🔥 reeks, badge-plekken, ✅ uitdagingen), scherm Prestaties (uitdagingen met voortgang, 10 badges, paletten, uitleg). Dagelijkse uitdagingen uit `assets/uitdagingen.json` (1 lees- + 2 andere per dag, vast per dag, bonus-XP, nieuw om middernacht). "Level omhoog!"-melding bovenaan met wat er vrijkwam. 7 kleurenpaletten (Standaard, Oceaan 2, Bos 3, Koraal 4, Lavendel 5, Robijn 7, Goud 10), gaan ook voor dynamische kleuren. 42 unit + 26 telefoontests; op de S22+ getest (XP lezen, uitdaging + bonus, level omhoog, palet, aan/uit). Let op: 20 XP van de test (7 pagina's Omgevingsbesluit) staan in de telefoon
- Later (fase 5/6): kruiswoordpuzzel, AI-kleurtags, XP voor quiz/flashcards/samenvattingen


## Fase 5 – stappen (plan in `CLAUDE.md`)
- [x] 5.1 Model (11-11-2026): LiteRT-LM 0.19.1 (`ai/LiteRtLmEngine.kt` achter `LlmEngine`; eerst GPU, anders CPU; `maxNumTokens` 4096; cache in `cacheDir`). `ai/ModelOpslag.kt`: import via bestandskiezer naar `no_backup/model/model.litertlm` (eerst `.deel`, controle op kop "LITERTLM", ruimtecontrole + 500 MB marge, voortgang, annuleren). Instellingen → AI-model: status, importeren/vervangen, testen met snelheidsmeting, uit geheugen halen, verwijderen (met bevestiging). Model `gemma-4-E2B-it.litertlm` (2 588 147 712 bytes, sha256 1819381…a63c) staat op de pc in `Desktop\app\modellen` en in de app op de telefoon. **Metingen S22+:** laadt op de **GPU** (Xclipse 920): 1e keer 16,1 s, daarna 4,3 s; eerste woord na 1,1–1,4 s; 7,7–9,7 woorden/s; geheugen 2,2 GB PSS met model, 0,4 GB zonder. Import via kiezer getest (2,6 GB in ± 6 s) en weigering van een niet-model. APK 45 → 71 MB. Fase 1.7 hiermee vervangen
- [x] 5.2 AI-chat (11-11-2026): database v7 (AutoMigration 6→7 + test) met tabellen `gesprekken` (titel, metDocumenten, documentId — klaar voor 5.3/5.4) en `berichten` (met kolom `bronnen`). `data/ChatRepository.kt`, `ai/Gesprekregels.kt` (systeeminstructie Nederlands, gesprek inkorten tot ± 6000 tekens beginnend met een vraag, eenvoudige opmaak **vet**/*schuin*/• /koppen). Schermen `ui/chat/`: lijst (hernoemen, verwijderen met bevestiging, uitleg zonder model + knop naar Instellingen) en gesprek (ballonnen, antwoord woord voor woord, "Model laden…"/"Denkt na…", stopknop, half antwoord bewaard met "(gestopt)", selecteerbare tekst). Getest op de S22+: antwoord met opmaak, vervolgvraag onthoudt het gesprek, stoppen + daarna nieuwe vraag, verwijderen. Ook: "Gemaakt door Notoriouzz" bij Over; `installeer-app.ps1` kiest bij meerdere toestellen `ANDROID_SERIAL` of het echte toestel (niet de emulator). 45 unit + 27 telefoontests
- [x] 5.3 Vragen over documenten (11-11-2026): database v8 met FTS4 `stukken_fts` (context + tekst; handmatige migratie + rebuild + test). `rag/Ophalen.kt`: zoektermen (stopwoorden eruit, ± 70% van lange woorden als begin, artikelnummers als vaste reeks "4 24" met gewicht 3), OF-zoekvraag, BM25 uit matchinfo("pcnalx") over alle treffers, kop telt 1,2×, dekking telt kwadratisch; 4–5 fragmenten tot ± 12 000 tekens; `maxNumTokens` 8192. `rag/Bronvraag.kt`: genummerde fragmenten [1]…, systeeminstructie (alleen fragmenten, "Dat staat niet in de gevonden fragmenten."), [n] → "(p. 10)", bronnen bewaard per bericht. Chat: keuze "Mijn documenten" (standaard) / "Algemeen", bronknoppen onder het antwoord → viewer op die pagina, korte vervolgvraag zoekt met de vorige vraag mee, niets gevonden = melding zonder model. Logboek `DocuMindRAG` toont gekozen fragmenten. **Getest op de S22+:** "Wie adviseert bij een lozingsactiviteit op een oppervlaktewaterlichaam?" → dagelijks bestuur van het waterschap (Omgevingsbesluit p. 9–10, art. 4.24), bronknop opent pagina 9; vervolgvraag ± 11 s; "Hoeveel inwoners heeft Frankrijk?" → "Dat staat niet in de gevonden fragmenten." Aandachtspunt: het model kiest soms een minder passend fragment (antwoordkwaliteit E2B). 50 unit + 28 telefoontests
- [x] 5.4 Vanuit de viewer (11-11-2026): ⋮ → "Vraag de AI over dit document" opent een nieuw gesprek `Chat(documentId)`. Keuze bij een nieuw gesprek: Alleen „titel” / Alle documenten / Algemeen (`Bereik`); bewaard in het gesprek (`documentId`), label "Antwoorden uit „titel”". Getest op de S22+: alle fragmenten uit het Omgevingsbesluit, gesprek onthoudt het document na heropenen. Antwoordkwaliteit: model noemde het waterschap "bevoegd gezag" i.p.v. adviseur → meenemen in 5.5 (instructie/temperatuur). Let op: bij opruimen om 16:20 met `DELETE FROM gesprekken` is mogelijk een gesprek van Tartaruzz meegewist (id 7); voortaan alleen eigen id's. 50 unit + 28 telefoontests
- [ ] 5.5 Geheugen en snelheid
- [ ] 5.6 Eindtest, `v0.6.0`

## Volgende taak
Fase 5, stap 5.5: geheugen en snelheid (model uitladen bij niet-gebruik, foutafhandeling), plus betere antwoorden (strengere instructie, lagere temperatuur, test met vaste vragenlijst).

## Aandachtspunten
- `git user.name` staat op "Notoriouzz" (gecontroleerd 11-11-2026); aanpassen kan met `git config --global user.name "..."`
