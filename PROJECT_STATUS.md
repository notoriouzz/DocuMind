# PROJECT_STATUS – DocuMind

Laatst bijgewerkt: 24-12-2026 · Modus: BUILD · Werkomgeving vanaf fase 2: **Claude Code**

## Kernbeslissingen
- Kotlin + Jetpack Compose (Material 3), MVVM, één app-module, handmatige DI (`AppContainer`)
- `minSdk 36`; compile/target volgens de actuele Android Studio-standaard
- Package/applicationId: `nl.documind.app`
- PDF: ingebouwde `PdfRenderer` (API 35+); OCR: Tesseract4Android (besluit 11-11-2026, ML Kit afgewezen)
- AI: LiteRT-LM + Gemma 4 E2B (model los importeren, nooit in de APK of Git)
- Opslag: Room (+FTS), DataStore, app-privé bestanden; achtergrondtaken via WorkManager
- Werkmap: `$env:USERPROFILE\Desktop\app` · project (vanaf fase 2): `...\Desktop\app\DocuMind` · GitHub-repo `notoriouzz/DocuMind` (open source, GPL-3.0; **openbaar sinds 13-12-2026**; eerder privé tot alles klaar was, besluit Tartaruzz 12-12-2026)
- Scripts: `DocuMind\scripts\` (01–04 = installatie fase 1; `build`, `installeer-app`, `test-alles`, `backup` = dagelijks gebruik)
- Details: `docs/ANALYSE.md` · Ideeën en aanbevelingen (onderzoek 12-2026): `docs/AANBEVELINGEN.md`

## Omgeving
- Pc: Windows 11 Home (build 26300), i7-1165G7 (8 threads), 15,7 GB RAM, 295 GB vrij op C:, PowerShell 5.1, winget 1.29
- Telefoon: Galaxy S22+ SM-S906B, ADB-serienummer: zie `adb devices`. **Sinds 12-2026: LineageOS 24.0 nightly = Android 17 (API 37)** (eerder 23.2 / Android 16). Telefoon is in 12-2026 gereset: app, model en testdocumenten opnieuw gezet; voorleesprogramma opnieuw ingericht (opgelost 11-12-2026: SherpaTTS + stem nl_NL-alex-medium)
- ADB 1.0.41 al aanwezig en in PATH (losse platform-tools)

## Fases
- [x] 1 Ontwikkelomgeving (alleen 1.7 open, optioneel vóór fase 5)
- [x] 2 Projectbasis (tag `v0.2.0`, 11-11-2026)
- [x] 3 Documentbeheer (tag `v0.3.0`, 11-11-2026)
- [x] 4 Documentverwerking (tag `v0.4.0`, 11-11-2026)
- [x] 4b Lezen, luisteren, delen (tag `v0.5.0`, 11-11-2026; de gamificatie uit 4b.5 is op 11-12-2026 weer verwijderd)
- [x] 5 Lokale AI (`v0.6.0`, 11-12-2026) — vervolg 5.7 en 5.8 ook klaar
- [x] 6 Studiefuncties (`v0.7.0`, 12-12-2026)
- [x] 7 Optimalisatie (`v0.8.0`, 12-12-2026)
- [x] 8 Eindproduct (`v1.0.0`, 13-12-2026); repo openbaar sinds 13-12-2026
- [x] 9 Na versie 1: minder functies, voorlezen echt goed (`v1.1.0`, 23-12-2026)
- [x] 10 Aanbevelingen na versie 1.1.0 (`v1.2.0`, 23-12-2026)
- [x] 11 Talen en doorpraten na een samenvatting (`v1.3.0`, 24-12-2026)
- [ ] 12 Updates, telefoonstemmen, zoeken en grote documenten (branch `fase12`, nog niet op een telefoon getest)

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
- [x] 2.2 `.gitignore`, `.gitattributes`, `README.md`; eerste commit; privé-repo https://github.com/notoriouzz/DocuMind (branch `main`)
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
- [x] ~~4b.5 Gamificatie~~ **Verwijderd op 11-12-2026 (besluit Tartaruzz: geen toegevoegde waarde).** Database v9 haalt de tabel `xp` weg (migratie 8→9 + test); paletten, prestatiesscherm, XP-balk en instelling zijn weg. Oorspronkelijk: (aan/uit in Instellingen, standaard aan; `study/Spel.kt` = regels, `study/GamificatieRepository.kt`, `ui/spel/SpelUi.kt`): XP in Room-tabel `xp` (database v6, AutoMigration 5→6 + test) met unieke sleutel per actie: pagina 4 s in beeld of beluisterd 1 XP (per pagina 1× per dag), bladwijzer 2, markeerwoord 3, notitie 10, document 20 (flashcard 25 / samenvatting 50 klaar voor fase 6). Levels (drempels 0/100/300/600/1000 …), XP-balk in de kop van het startscherm (level, balk, 🔥 reeks, badge-plekken, ✅ uitdagingen), scherm Prestaties (uitdagingen met voortgang, 10 badges, paletten, uitleg). Dagelijkse uitdagingen uit `assets/uitdagingen.json` (1 lees- + 2 andere per dag, vast per dag, bonus-XP, nieuw om middernacht). "Level omhoog!"-melding bovenaan met wat er vrijkwam. 7 kleurenpaletten (Standaard, Oceaan 2, Bos 3, Koraal 4, Lavendel 5, Robijn 7, Goud 10), gaan ook voor dynamische kleuren. 42 unit + 26 telefoontests; op de S22+ getest (XP lezen, uitdaging + bonus, level omhoog, palet, aan/uit). Let op: 20 XP van de test (7 pagina's Omgevingsbesluit) staan in de telefoon
- ~~Later: kruiswoordpuzzel~~ (geschrapt 12-12-2026); AI-kleurtags: zie 6.5


## Fase 5 – stappen (plan in `CLAUDE.md`)
- [x] 5.1 Model (11-11-2026): LiteRT-LM 0.19.1 (`ai/LiteRtLmEngine.kt` achter `LlmEngine`; eerst GPU, anders CPU; `maxNumTokens` 4096; cache in `cacheDir`). `ai/ModelOpslag.kt`: import via bestandskiezer naar `no_backup/model/model.litertlm` (eerst `.deel`, controle op kop "LITERTLM", ruimtecontrole + 500 MB marge, voortgang, annuleren). Instellingen → AI-model: status, importeren/vervangen, testen met snelheidsmeting, uit geheugen halen, verwijderen (met bevestiging). Model `gemma-4-E2B-it.litertlm` (2 588 147 712 bytes, sha256 1819381…a63c) staat op de pc in `Desktop\app\modellen` en in de app op de telefoon. **Metingen S22+:** laadt op de **GPU** (Xclipse 920): 1e keer 16,1 s, daarna 4,3 s; eerste woord na 1,1–1,4 s; 7,7–9,7 woorden/s; geheugen 2,2 GB PSS met model, 0,4 GB zonder. Import via kiezer getest (2,6 GB in ± 6 s) en weigering van een niet-model. APK 45 → 71 MB. Fase 1.7 hiermee vervangen
- [x] 5.2 AI-chat (11-11-2026): database v7 (AutoMigration 6→7 + test) met tabellen `gesprekken` (titel, metDocumenten, documentId — klaar voor 5.3/5.4) en `berichten` (met kolom `bronnen`). `data/ChatRepository.kt`, `ai/Gesprekregels.kt` (systeeminstructie Nederlands, gesprek inkorten tot ± 6000 tekens beginnend met een vraag, eenvoudige opmaak **vet**/*schuin*/• /koppen). Schermen `ui/chat/`: lijst (hernoemen, verwijderen met bevestiging, uitleg zonder model + knop naar Instellingen) en gesprek (ballonnen, antwoord woord voor woord, "Model laden…"/"Denkt na…", stopknop, half antwoord bewaard met "(gestopt)", selecteerbare tekst). Getest op de S22+: antwoord met opmaak, vervolgvraag onthoudt het gesprek, stoppen + daarna nieuwe vraag, verwijderen. Ook: "Gemaakt door Notoriouzz" bij Over; `installeer-app.ps1` kiest bij meerdere toestellen `ANDROID_SERIAL` of het echte toestel (niet de emulator). 45 unit + 27 telefoontests
- [x] 5.3 Vragen over documenten (11-11-2026): database v8 met FTS4 `stukken_fts` (context + tekst; handmatige migratie + rebuild + test). `rag/Ophalen.kt`: zoektermen (stopwoorden eruit, ± 70% van lange woorden als begin, artikelnummers als vaste reeks "4 24" met gewicht 3), OF-zoekvraag, BM25 uit matchinfo("pcnalx") over alle treffers, kop telt 1,2×, dekking telt kwadratisch; 4–5 fragmenten tot ± 12 000 tekens; `maxNumTokens` 8192. `rag/Bronvraag.kt`: genummerde fragmenten [1]…, systeeminstructie (alleen fragmenten, "Dat staat niet in de gevonden fragmenten."), [n] → "(p. 10)", bronnen bewaard per bericht. Chat: keuze "Mijn documenten" (standaard) / "Algemeen", bronknoppen onder het antwoord → viewer op die pagina, korte vervolgvraag zoekt met de vorige vraag mee, niets gevonden = melding zonder model. Logboek `DocuMindRAG` toont gekozen fragmenten. **Getest op de S22+:** "Wie adviseert bij een lozingsactiviteit op een oppervlaktewaterlichaam?" → dagelijks bestuur van het waterschap (Omgevingsbesluit p. 9–10, art. 4.24), bronknop opent pagina 9; vervolgvraag ± 11 s; "Hoeveel inwoners heeft Frankrijk?" → "Dat staat niet in de gevonden fragmenten." Aandachtspunt: het model kiest soms een minder passend fragment (antwoordkwaliteit E2B). 50 unit + 28 telefoontests
- [x] 5.4 Vanuit de viewer (11-11-2026): ⋮ → "Vraag de AI over dit document" opent een nieuw gesprek `Chat(documentId)`. Keuze bij een nieuw gesprek: Alleen „titel” / Alle documenten / Algemeen (`Bereik`); bewaard in het gesprek (`documentId`), label "Antwoorden uit „titel”". Getest op de S22+: alle fragmenten uit het Omgevingsbesluit, gesprek onthoudt het document na heropenen. Antwoordkwaliteit: model noemde het waterschap "bevoegd gezag" i.p.v. adviseur → meenemen in 5.5 (instructie/temperatuur). Let op: bij opruimen om 16:20 met `DELETE FROM gesprekken` is mogelijk een gesprek van Tartaruzz meegewist (id 7); voortaan alleen eigen id's. 50 unit + 28 telefoontests
- [x] 5.5 Geheugen, snelheid en antwoordkwaliteit (11-11-2026). Gecommit 11-12-2026 na hertest op Android 17 (51 unit + 29 telefoontests). Kwaliteitstest op Android 17 (11-12-2026, alleen Omgevingsbesluit op de telefoon): 5/6 goed, ± 13,4 s per vraag, model laadt op de GPU in 19 s; bij "in werking" was het zoeken goed (art. 15.1) maar liet het antwoord "bij koninklijk besluit" weg (wisseling in het model). **Kwaliteitstest** `androidTest/…/ai/AiKwaliteitTest.kt` (alleen met `-e ai 1`, zie kop van het bestand; laat de app staan met `leaveApksInstalledAfterRun`): 6 vragen over het Omgevingsbesluit met bekend antwoord. Metingen S22+: oude instructie (temp 0,6, 5 fragm.) 5/6 · 11,7 s; lang citeren 6/6 · 26,7 s; **gekozen: kort antwoord + kort letterlijk citaat, temp 0,3, 3 fragmenten: 6/6 · 13,5 s**. Verbeteringen ophalen: titelbonus ×2 als de vraag de documenttitel noemt. Model: `maxOutputToken` 768 (voorkomt eindeloos herhalen). **Geheugen:** model gaat na 5 min zonder gebruik uit het geheugen en meteen bij `onTrimMemory(BACKGROUND)`; gemeten 2,45 GB → 0,22 GB. Begrijpelijke laadfout (te weinig werkgeheugen / opnieuw importeren)
- [x] 5.5b Ontwerp (11-12-2026, besluiten Tartaruzz): review met UI/UX Pro Max → `docs/ontwerp-opties.html`; Tartaruzz koos **optie C + fixes uit A**. Gebouwd: geen startmenu meer; 4 hoofdschermen Documenten · Zoeken · AI · Studeren in een **zwevende pil** onderin (`ui/PilBalk.kt`, compact naar Tartaruzz' voorbeeld; de 3 mock-ups in `docs/pil-ontwerpen.html` zijn afgewezen): 4 pictogrammen + uitstekende **+** in het midden (Documenten/Zoeken/Studeren = PDF importeren, AI = nieuw gesprek); inhoud loopt onder de pil door, eromheen blijft tikbaar, lijsten/meldingen houden `RuimteVoorPil` vrij. Tandwiel rechtsboven op elk hoofdscherm; viewer/gesprek/instellingen zonder pil. **Bibliotheek opgegaan in Documenten** (filters Alles/Favorieten/map/tag, zoeken op titel, mappenbeheer via mapknop; kaarten/lijst in het sorteermenu). Kaart **"Verder lezen"** (laatst geopend document + pagina). **Studeren**-tab met uitleg wat er in fase 6 komt (geen doodlopende tegels). Voorbeeldvragen bij een nieuw gesprek. Zoekfragmenten zonder dubbele spaties. Instellingen: AI-model bovenaan, "Testen" als gewone knop. **Inhoudsopgave:** "pagina 2" bij Hoofdstuk 1–4 bleek te kloppen; wel opgelost dat zinnen als "Hoofdstuk 2 van deze toelichting…" als kop telden (`KopHerkenner`: naam na het nummer begint met hoofdletter of, bij artikel, met "("; `StructuurBouwer.VERSIE` 4): Omgevingsbesluit 478 → 432 koppen; "Hoofdstuk 3 aanwijzing…" (kleine letter, p. 267) valt daardoor weg. AiKwaliteitTest daarna 5/6, 13,7 s (gelijk). Alles getest op de S22+; unit tests + lint groen
- [x] 5.6 Eindtest (11-12-2026), versie 0.6.0, tag `v0.6.0`. Bijgewerkt: LiteRT-LM 0.19.1 → 0.20.1, AGP 9.5.3, Lifecycle 2.11.1, KSP 2.3.14, Compose-BOM 2026.12.00 (vraagt compileSdk 37.1: `release(37) { minorApiLevel = 1 }`, SDK stond al op de pc). Kotlin 2.5.0 + serialization 1.13.0 eerst apart gehouden (grotere sprong: compiler, Compose-compiler en KSP/Room moeten meekunnen); direct daarna los bijgewerkt en getest (bouwen, unit + 30 telefoontests groen). Temperatuur documentvragen 0,3 → **0,1** (AiKwaliteitTest: 0,3 = 5/6 · 14,4 s; 0,1 = 5/6 · 12,9 s; 0,0 = 5/6 · 13,2 s; fout is steeds "bij koninklijk besluit" weggelaten bij inwerkingtreding; oude instructie A haalde deze keer 6/6 · 12,4 s, maar met 6 vragen is dat toeval-gevoelig). **Voorlezen-fout opgelost:** zonder standaard-voorleesprogramma in de Android-instellingen (`tts_default_synth` leeg) kiest Android alleen een systeemprogramma, dus SherpaTTS startte nooit ("Geen voorleesprogramma"). `Voorlezer` geeft nu zelf het programma mee: de standaard, anders het eerste dat op de telefoon staat. Getest: voorlezen met `nl_NL-alex-medium`, zin gemarkeerd. 30 telefoontests + unit tests + lint groen.
- [x] 5.7 Zoeken op betekenis (11-12-2026). Zoekmodel **EmbeddingGemma 2 Text 270M** (`embeddinggemma-2-text-270m.litertlm`, 165 MB, Apache-2.0, staat in `Desktop\app\modellen`) via de `EmbeddingEngine` van LiteRT-LM (geen nieuwe bibliotheek). `ai/ZoekModel.kt`: laadt op de GPU (anders CPU), 256 getallen per stuk (genormaliseerd), invoer tot 2048 tokens, gaat na 2 min zonder gebruik uit het geheugen. Opmaak volgens de modelkaart: vraag `task: question answering | query: …`, stuk `title: <kop> | text: …`. Database v10: tabel `stukvectoren` (verdwijnt mee met het stuk). De achtergrondtaak (`TekstLeesWorker`, stap 4) rekent vectoren uit voor stukken zonder vector: Omgevingsbesluit 513 stukken in 5 min 14 s. `Ophaler`: woorden-ranglijst (BM25) + betekenis-ranglijst samengevoegd met Reciprocal Rank Fusion (`rag/Vectoren.kt`, met unit test); zonder zoekmodel alleen woorden zoals voorheen. Instellingen: blok "Zoeken op betekenis" (importeren/verwijderen, voortgang "x van y tekststukken"); ander model = vectoren opnieuw. Op de telefoon via USB: `no_backup/model/zoekmodel.litertlm`. **Meting** (`AiKwaliteitTest`, 6 vragen + 3 dezelfde vragen in andere woorden): hybride **6/9** · 14,6 s; alleen woorden 5/9 · 12,6 s. Winst: "in werking treden" nu goed. De 3 omschreven vragen falen nog bij beide: betekenis vindt dan vooral stukken uit de toelichting (gewone taal) i.p.v. het artikel. **Snowball-stemmer uitgesteld:** onze zoekindex is niet gestamd en we zoeken op woordbegin; Snowball verandert woorden ("gewijzigd" → "wijzig") en zou dan juist minder vinden. Kan pas met een gestamde kopie van de index; nu weinig winst omdat betekenis woordvormen al opvangt. 30 telefoontests + unit tests groen
- [x] 5.8 Voorlezen ingebouwd (11-12-2026). **sherpa-onnx 1.13.8** (Apache-2.0) als AAR in `app/libs` (alleen arm64, 12 MB; uit de GitHub-release, andere processors eruit gehaald). **Let op: 2.x niet gebruiken**: daar is espeak-ng uitgehaald en geeft elke Piper-zin "Failed to convert … to token IDs" (eerst geprobeerd met 2.0.4). Stem **`nl_NL-alex-medium` int8** (Piper, CC0, 37 MB uitgepakt) in `app/src/main/assets/stem/`, **niet in Git** (`.gitignore`); ophalen met `scripts\haal-stem.ps1`. `ui/viewer/IngebouwdeStem.kt`: kopieert de stem bij eerste gebruik naar `no_backup/stem` (± 1 s), laadt in ± 2 s, maakt zin voor zin audio (2 threads, CPU) en speelt af met `AudioTrack` (22 kHz); de volgende zin wordt al gemaakt terwijl de vorige klinkt. `Voorlezer`: eerst de ingebouwde stem, anders (geen stem in de app / laadt niet / een hele pagina zonder geluid) de Android-voorleesfunctie zoals voorheen. Markeren per zin werkt zoals eerst. Getest op de S22+: geluid komt uit DocuMind zelf, zin gemarkeerd, pagina 1 → 2 → 3 → "Einde van het document", pauze (geluid stil), hervatten, stoppen, snelheid 1,25×. Niet getest: terugval naar de systeemstem zonder stem in de APK (zelfde code als voorheen). **Niet gedaan:** meelezen per woord (Piper geeft geen woordtijden). Licenties in `docs/LICENTIES.md`. 30 telefoontests + unit tests + lint groen
- [x] Open source, voorbereiding (12-12-2026): Instellingen → Over toont "Gemaakt door **Tartaruzz**" en een nieuw blok "Gebruikte onderdelen en licenties" (zelfde lijst als `docs/LICENTIES.md`). Getest op de S22+. CLAUDE.md nagekeken met de skill `claude-md-improver` (plugin `claude-md-management` van Anthropic, geïnstalleerd): afgeronde fase 5-planning vervangen door "Valkuilen", commando's voor telefoontests/AI-test/stem toegevoegd, werkafspraak "geen bevestiging vragen" vastgelegd. Licentie: **GPL-3.0** (besluit Tartaruzz 12-12-2026, stem blijft).
- [x] Open source, opschonen (12-12-2026): hele Git-geschiedenis herschreven (`git filter-branch`, alle 53 commits en 5 tags): voornaam → "Tartaruzz", pc-pad → `$env:USERPROFILE`, telefoon-serienummer → `<serienummer>`; controle over alle commits, berichten en tags: 0 treffers. Reservekopie van de oude geschiedenis: `Desktop\app\DocuMind-reserve-voor-opschonen.bundle` (alleen lokaal, bevat de oude gegevens). Toegevoegd: `LICENSE` (GPL-3.0), `CONTRIBUTING.md`, README met Engelse samenvatting, modelbronnen en licentie-uitleg; in de app Instellingen → Over → Licentie. CLAUDE.md: regel "geen persoonsgegevens in de repo" en licentieregel voor overgenomen code.

- [x] Instellingen in de opzet van TeamCreatorr (12-12-2026, wens Tartaruzz): koppen boven de kaarten; nieuw: **Hulp** (Handleiding met 8 uitklapbare onderwerpen), **Steun** (Ko-fi, opent de browser), **Over** (versie met logo, maker, broncode, Open-source onderdelen). Onderdelen staan op een eigen scherm met uitklapkaarten en de volledige licentietekst. libjpeg en libpng (zitten in Tesseract4Android) ontbraken in de bronvermelding en zijn toegevoegd. Getest op de S22+. De link Broncode werkt voor anderen pas als de repo openbaar is.

## Fase 6 – stappen
- [x] 6.0 Instellingen met Hulp, Steun en Over; handleiding en open-source onderdelen met licenties (12-12-2026)
- [x] 6.1 Samenvatten (12-12-2026). Studeren → Samenvattingen, of in een document via ⋮.
  - **Kiezen (wens Tartaruzz):** één of meer hoofdstukken aanvinken, of pagina's van–tot. Herkent de app geen hoofdstukken (of meer dan 40), dan alleen pagina's. Vooraf staat er hoeveel pagina's en hoelang. De app stelt een naam voor ("Hoofdstuk 4, 8 en 11", "Pagina 3–10"); aanpassen kan meteen of later.
  - **Werking:** elk deel (± 7.000 tekens) → hoofdstuk → geheel (`study/Samenvatter.kt`), op de achtergrond (`work/StudieWorker.kt`), elke stap bewaard, dus stoppen en verdergaan kan. Database v12: `samenvattingen` + `samenvatting_delen`.
  - **Gemeten op de S22+:** 11 pagina's (toelichting hoofdstuk 11) in 7 stappen: 1 minuut 40; ± 14 s per stap; telefoon 31 °C. Het hele Omgevingsbesluit (417 p.) zou ± 65 minuten duren: **niet getest**, wel met waarschuwing mogelijk.
  - **Taalkwaliteit:** met 14.000 tekens per keer maakte het model kapotte woorden ("milieueukenmerken", "merbeoordeling") en halve zinnen. Korter (± 6.000) plus "schrijf volledige zinnen" loste het meeste op, maar kost meer stappen (eerst 60 s, nu 100 s voor hetzelfde hoofdstuk). Af en toe nog een tik- of grammaticafout; dat is de grens van een klein model.
  - De toelichting en bijlagen van een wet zijn nu eigen onderdelen (`StructuurBouwer.VERSIE` 6); voorheen hingen ze onder het laatste artikel.
- [x] 6.2 Flashcards (12-12-2026). Studeren → Flashcards, of in een document via ⋮. Zelfde keuze van hoofdstukken/pagina's en eigen naam als bij samenvatten.
  - **Maken:** per deel tekst 3 of 4 kaartjes (`study/Kaartjes.kt`), op de achtergrond (`work/StudieWorker.kt`), stoppen en verdergaan kan. De AI geeft de eerste 8 woorden van de bronzin; de app zoekt de hele zin op in de tekst. Staat die er niet in, dan vervalt het kaartje. Elk kaartje linkt naar zijn pagina en is aan te passen of te verwijderen.
  - **Oefenen:** eigen FSRS-6 (`study/Fsrs.kt`, tests vergelijken met py-fsrs), per stapel of alles tegelijk, hoogstens 20 per ronde. Database v13: tabellen voor stapels en kaartjes.
  - **Geen JSON maar een vaste regelvorm** (`ResponseFormat.regex`): met JSON schreef het model soms honderden lege regels. Gemeten op de S22+: JSON 11 pagina's in 6 delen 295 s (18 van 24 kaartjes goed); regelvorm ± 25 s per deel (4 delen los gemeten, 16 van 16 goed). In de app: 3 pagina's wettekst in 2 delen 52 s, 5 van 8 goed. Het hele hoofdstuk is met de regelvorm **niet** opnieuw gemaakt.
  - **Taalkwaliteit:** de bronzin klopt altijd letterlijk, maar vraag en antwoord niet gegarandeerd. Soms een kromme vraag ("Wie bestaat de Commissie…"), vooral bij kale wetsartikelen; toelichtende tekst gaat beter.
- [x] 6.3 Quiz (12-12-2026). Studeren → Quiz, of de knop Quiz in een stapel flashcards.
  - **Werking:** hoogstens 10 meerkeuzevragen per ronde uit een stapel (`study/Quizronde.kt`, `ui/studeren/QuizScherm.kt`). De foute keuzes zijn antwoorden van ándere kaartjes, zo gekozen dat ze erop lijken (lengte, getal, ja/nee) maar niet ook goed zijn. Na elk antwoord meteen goed/fout met de bron; aan het eind score, foute vragen nalezen en "Fouten opnieuw". Laatste score per stapel (database v14).
  - **Bewust geen AI:** eerst geprobeerd met door het model bedachte foute antwoorden. Die waren te vaak toch goed; na een controleronde bleven 3 van 12 vragen over. Niet opnieuw proberen met dit model.
  - **Vragen uit het document zelf:** genummerde vragen met "Antwoord:" neemt de app letterlijk over als flashcards, zonder AI (`Kaartjes.uitDocument`). Getest op een eigen cursussamenvatting van 69 pagina's: 84 van 84 goed, klaar binnen enkele seconden.
  - **AI-kaartjes nagekeken:** 14 pagina's in 3 min 11 gaf 31 kaartjes; bij nalezen klopten er ± 8 inhoudelijk niet. Daarom kijkt het model zijn eigen kaartjes nu na (± 7 s extra per deel): in een proef gingen 4 van die 8 weg en geen goede. **Er blijven dus fouten in zitten**; de handleiding zegt: eerst nalezen. Het maken mét deze controle is alleen met een nagemaakt model en los getest, nog niet in een hele stapel.
  - Ook: koppen als "Hoofdstuk 1 – Naam" en "Bijlage – Naam" worden herkend (`StructuurBouwer.VERSIE` 8), en een bronzin stopt niet meer bij "art. 7".

- [x] 6.3b Word en andere documenten importeren (12-12-2026, wens Tartaruzz): **docx, doc, odt, rtf, txt, md, html en epub**, naast PDF.
  - **Keuze:** de app maakt er bij het importeren zelf een PDF van (pakket `invoer`: per soort een lezer → `Blok`ken → `PdfMaker`). Zo werken paginanummers, zoeken, voorlezen en studeren zonder aanpassing. Geen nieuwe bibliotheek; alles in eigen code.
  - **Koppen uit het bestand zelf** (Word-stijlen, e-boek) worden naast de PDF bewaard (`<hash>.pdf.koppen`) en gaan vóór het herkennen in de tekst. Een inhoudsopgave uit Word wordt overgeslagen: die paginanummers kloppen niet meer.
  - **Getest:** een cursussamenvatting van 68 pagina's als docx en doc (134 koppen, via de oude PDF waren dat er 7; beide 84 vragen overgenomen) en een e-boek van 176 pagina's, samen binnen een halve minuut. Eén testdocument in vijf soorten staat in `app/src/androidTest/assets/invoer`; ook 750 expres beschadigde bestanden: geen vastloper.
  - **Grenzen:** opmaak is eenvoudiger dan in Word. Bij `.doc` gaan vet/cursief, afbeeldingen, voetnoten en automatische nummers niet mee. Afbeeldingen als EMF/WMF/SVG worden overgeslagen. Delen geeft de PDF. Test-`.doc` en `.rtf` komen uit LibreOffice, niet uit Word zelf; een bestand met wachtwoord is alleen voor odt nagebootst. PowerPoint en Excel kunnen (nog) niet.

- [x] 6.4 Mindmap (12-12-2026): Studeren → Mindmaps, of het menu in een document. De koppen van het document als uitklapbare kaart; schuiven, zoomen, en onderin de volledige titel met een knop naar de pagina. Zonder AI.
  - **Keuze:** zelf getekend in Compose (`study/Mindmap.kt`, `ui/studeren/MindmapSchermen.kt`) in plaats van markmap in een WebView. Dat scheelt een download, een licentie en een ingebouwde browser, en thema, lettergrootte en schermlezer werken vanzelf mee.
  - **Getest op de S22+:** Omgevingsbesluit (417 pagina's, 438 koppen) en een Word-samenvatting (68 pagina's, 134 koppen); uitklappen, slepen, naar de pagina en terug naar dezelfde plek, licht en donker. Knijpen om te zoomen is niet getest: dat kan niet via adb.
  - **Grens:** een mindmap is zo goed als de herkende koppen. Uit een PDF komen er vaak minder dan uit het Word-bestand.

- [x] 6.5 Vijf wensen van Tartaruzz (12-12-2026).
  - **Meelezen per woord:** het woord dat klinkt wordt oranje, in de PDF en in "Alleen tekst". De ingebouwde stem geeft geen woordtijden, dus de app schat ze: verdeeld naar woordlengte, met de hoorbare pauzes na leestekens als houvast (`IngebouwdeStem.woordBegin`). Gemeten op de S22+ met 4 zinnen: gemiddeld ± 0,1 s ernaast, hoogstens ± 0,3 s. Bij een los voorleesprogramma geldt de tijd die dat programma doorgeeft, anders de hele zin; **dat pad is niet getest**.
  - **AI-kleurtags:** viewer → ⋮ → Woorden markeren → "Laat de AI woorden kiezen" (`study/Kleurtags.kt`). Uit hoogstens 7.000 tekens vanaf de huidige pagina: begrippen geel, namen blauw, getallen en termijnen groen. Alleen woorden die letterlijk in de tekst staan. "AI-woorden wissen" laat eigen woorden staan (database v15, kolom `doorAi`). Gemeten: 2 pagina's wettekst 18 s, ± 3 pagina's samenvatting 16 s, elk 8 woorden. Markeerwoorden zijn nu ook zichtbaar in "Alleen tekst".
  - **Back-up uit:** `allowBackup="false"` en alles uitgesloten in `data_extraction_rules.xml`. Gevolg: op een nieuwe telefoon begin je leeg.
  - **Dunne lijnpictogrammen** in de balk onderin (eigen tekening, `ic_pil_*`).
  - **Licht thema en letters op 2×:** bijna alle schermen bekeken. Opgelost: afgekapte knoppen bij Oefenen (nu 2 × 2), de lijstweergave (gegevens onder de naam), mindmapblokken die niet meegroeiden, titels die midden in een woord braken of wegvielen. In het lichte thema zelf geen fouten gevonden. Niet bekeken: handleiding, licentieteksten, een lopend AI-gesprek en het selecteren van documenten.
  - 98 unit + 49 telefoontests, lint 0 fouten.

- [x] 6.6 Vraag over een pagina en vraag inspreken (12-12-2026), met het model dat er al op staat. Geen nieuwe bibliotheek.
  - **Vraag over deze pagina:** document → ⋮ → Vraag over deze pagina. De pagina gaat als afbeelding én als tekst mee, bij elke vraag opnieuw. Het gesprek onthoudt zijn pagina (database v16). Een antwoord duurt ± 7 tot 9 s; "leg uit" over een volle pagina langer.
  - **Waarom ook de tekst:** met alleen de afbeelding las het model kleine letters fout ("hoogstens twee" in plaats van veertien) en haalde het een tabel door elkaar. Met de tekst erbij klopten dezelfde vragen. De pagina in twee helften sturen hielp niet, en meer beelddetail (meer dan 280 tokens) weigert dit model.
  - **Vraag inspreken:** microfoon naast het lege invoerveld, hoogstens 29 s. Het model schrijft de vraag uit in het invoerveld en je verstuurt hem zelf. Meteen laten beantwoorden gaf slechte antwoorden. Gemeten met de ingebouwde stem als spreker: 6 van 8 vragen goed of bijna goed uitgeschreven, ± 2 s per vraag. Met geluid op de achtergrond gaat het slechter en komen er soms woorden bij.
  - **Geheugen:** ± 700 MB extra (3,0 GB in plaats van 2,35 GB). Daarom laadt de app dit deel pas bij de eerste pagina- of spraakvraag; omschakelen duurt ± 4 s.
  - **Getest op de S22+:** nieuwe en vervolgvraag, gescande pagina, heropenen, omschakelen, microfoon weigeren en toestaan, opnemen tot en met uitschrijven, opname annuleren. 101 unit + 50 telefoontests, lint 0 fouten. Met een echte stem getest door Tartaruzz: werkt goed.

- [x] 6.7 Eindtest fase 6 (12-12-2026), versie 0.7.0 (versionCode 7), tag `v0.7.0`.
  - **Nagelopen op de S22+:** samenvatting van 2 pagina's (21 s), flashcards van 2 pagina's (4 kaartjes), oefenen, quiz met uitslag, mindmap en vragen over een pagina. Ook een pagina-vraag terwijl de flashcards gemaakt werden: het model schakelt om en de kaartjes komen gewoon af.
  - **Opgelost:** de bronzin bij een kaartje eindigde soms op het nummer van het volgende lid ("… samen. 2."). Dat geldt voor nieuwe kaartjes.
  - **Grens, grote tabellen:** 4 vragen over een volle tabel (Omgevingsbesluit p. 56): 2 goed, 1 onvolledig, 1 fout. De app waarschuwt er nu voor bij "Vraag over deze pagina". Idee voor later: de kolommen met hun plek op de pagina aan het model geven.
  - Kromme vragen ("Wie bestaat de Commissie…") komen nog steeds voor; dat is bekend van 6.2.
  - 102 unit + 50 telefoontests, lint 0 fouten.

## Fase 7 – optimalisatie
- [x] 7.1 Gemeten en verbeterd (12-12-2026), versie 0.8.0 (versionCode 8), tag `v0.8.0`. Metingen op de S22+:

  | | Debug (tot nu toe) | Release (nu) |
  |---|---|---|
  | Koude start (mediaan van 7) | 837 ms | 237 ms |
  | Grootte van de app | 137 MB | 84 MB |
  | Geheugen, documentenlijst | 151 MB | 97 MB |
  | Geheugen, na 12× vegen in 417 pagina's | 358 MB | 295 MB |
  | Geheugen, op de achtergrond | 143 MB | 80 MB |
  | Haperende beelden bij vegen | 0,85% | 0% |

  - **Release-versie** is de versie voor dagelijks gebruik: `.\gradlew.bat installRelease`. Zelfde sleutel als debug, dus over elkaar heen te installeren. `run-as` (database lezen) werkt alleen met debug.
  - **Stem:** uitspraakwoordenboeken van ± 100 andere talen en twee ongebruikte bibliotheken gaan niet meer mee (`app/build.gradle.kts`). Nederlands en Engels blijven. Op de telefoon 37 → 21 MB. Laadtijd en spreektijd gelijk (3× gemeten); nieuwe test `StemTest`.
  - **Accu:** in rust tekent de app niets (0 beelden in 20 s, 50 ms rekentijd). Verbruik tijdens AI-werk is niet gemeten: de telefoon hing aan de kabel.
  - **Offline en privacy:** de app heeft geen toestemming voor internet (`INTERNET` ontbreekt in de release-versie), dus er kan niets verstuurd worden.
  - **Getest in de release-versie:** zoeken, AI-vraag met zoeken op betekenis, flashcards (1 pagina, 26 s), voorlezen met meelezen, import met OCR.
  - **Opgelost:** na het importeren stond het nieuwe document boven de rand van de lijst verstopt; de lijst scrollt er nu naartoe.
  - **Geprobeerd, niet gedaan:** vooruit gokken (*speculative decoding*, MTP): het model kan het, maar op deze GPU geen winst (samenvatting 14,2 s tegen 13,7 s, laden 2 s langer). Contextvenster 4096 in plaats van 8192: 7% sneller en 250 MB minder, maar te klein voor vragen over documenten.
  - 102 unit + 51 telefoontests, lint 0 fouten.

## Fase 8 – eindproduct
- [x] 8.1 Eigen sleutel (12-12-2026, akkoord Tartaruzz). `$env:USERPROFILE\appkeys\documind\` (buiten het project, nooit in Git): `documind.jks` + `sleutel.properties`. RSA 4096, geldig tot 2076, op naam van "Tartaruzz, DocuMind" (deze naam is voor iedereen zichtbaar in de app). Debug en release gebruiken allebei deze sleutel; ontbreekt de map, dan gebruikt Gradle de tijdelijke sleutel van Android Studio.
  - SHA-256 van het certificaat: `c38bcae63b3af797fda17d86fe6211e54a22975eded94452c8da96284f264dee`.
  - De app is daarvoor één keer verwijderd en opnieuw geïnstalleerd. Alle gegevens teruggezet uit een kopie op de pc, elk bestand met SHA-256 gecontroleerd; die kopie is daarna verwijderd (akkoord Tartaruzz).
  - **Nodig van Tartaruzz:** de map `appkeys\documind` ook op een andere plek bewaren (bijvoorbeeld een USB-stick). Zonder sleutel is bijwerken nooit meer mogelijk.
- [x] 8.2 Controle op persoonsgegevens (13-12-2026): bestanden, hele geschiedenis, commitberichten, auteurs, tags en metagegevens van de testbestanden zijn schoon; ook het wachtwoord van de sleutel staat nergens. **Vlak voor het openbaar zetten nog één keer herhalen.**
- [x] 8.3 README bijgewerkt (back-up staat uit, optimalisatie is klaar). Logo is er al sinds 3.1 (`docs/logo.svg`).
- [x] 8.4 Schermafbeeldingen in `screenshots/` en in beide README's (13-12-2026): vraag met bron, voorlezen, samenvatting, mindmap. Alleen openbare wettekst in beeld.
- [x] 8.5 GitHub-pagina in het Engels met Nederlandse versie ernaast, logo, korte functies en drie manieren om te installeren (13-12-2026, wens Tartaruzz). **De Download-knop werkt pas na de eerste release:** het bestand moet daar precies `DocuMind.apk` heten.
- [x] 8.6 **Versie 1.0.0** (versionCode 9), tag `v1.0.0`, GitHub-release met `DocuMind.apk` (13-12-2026, akkoord Tartaruzz). 102 unit + 51 telefoontests, lint 0 fouten. "Zelf bouwen" getest vanaf een verse kopie: zelfde app. Opgelost: `haal-stem.ps1` gebruikte het tar-programma van Git als dat vooraan in het pad stond.
  - **Nieuwe versie uitbrengen:** versie ophogen in `app/build.gradle.kts`, testen, committen, taggen, `assembleRelease`, APK kopiëren als `DocuMind.apk` en `gh release create vX.Y.Z DocuMind.apk`. De bestandsnaam moet precies zo blijven, anders werkt de Download-knop niet.

## Fase 9 – minder functies, voorlezen echt goed
Tartaruzz vroeg wat ik met de app zou doen (23-12-2026). Uitkomst: voorlezen wordt de belangrijkste functie, en wat weinig oplevert gaat eruit.
- [x] 9.1 Verwijderd (besluit Tartaruzz 23-12-2026): mindmap, flashcards door de AI, het plan voor Anki. Kaartjes maakt de app alleen nog van genummerde vragen met "Antwoord:" uit het document. **Bestaande stapels en kaartjes blijven staan.** De code staat nog in tag `v1.0.0`. De database is niet veranderd.
- [x] 9.2 Voorlezen (23-12-2026):
  - **Doorspelen** met het scherm uit of in een andere app. Android 17 dempte het geluid eerst zonder melding. Nu is er een dienst (`VoorleesService`) met bediening in de meldingen, op het vergrendelscherm en met een koptelefoon. Pauzeert bij ander geluid (daarna vanzelf verder) en als de koptelefoon losgaat. Na 10 minuten pauze stopt de dienst; in het document kun je dan nog verder.
  - **Verder bij de zin** na pauze of een andere snelheid; eerst begon de pagina opnieuw.
  - **Bediening:** zin terug/vooruit, slaaptimer (15/30/60 min), tikken op een zin om daar verder te gaan (PDF en tekstweergave), klein balkje op de hoofdschermen.
  - **Tekst** (`Voorleestekst`): terugkerende kop- en voetregels en paginanummers worden overgeslagen, zinnen lopen door over de paginagrens. Omgevingsbesluit (417 pagina's): de voetregel stond op alle pagina's en wordt nu nog op 1 pagina gelezen; 146 zinnen lopen nu heel over de grens.
  - Geen nieuwe bibliotheek. Nieuwe toestemmingen in het manifest: `FOREGROUND_SERVICE_MEDIA_PLAYBACK` en `WAKE_LOCK` (Android vraagt de gebruiker niets).
  - Getest op de S22+ met het geluid op 0: 98 unit + 48 telefoontests, lint 0 fouten. **Niet getest:** met een echte koptelefoon, een echt telefoongesprek en urenlang luisteren.
- [x] 9.3 Oefenen (23-12-2026, akkoord Tartaruzz): Flashcards en Quiz zijn samen één onderdeel **Oefenen** in Studeren. Kies een stapel, daarna Kaartjes of Quiz.
  - **Zelf kaartjes schrijven:** + → Zelf schrijven, of + in een bestaande stapel. Een stapel hoeft niet meer bij een document te horen (database v17, migratie met test; 84 echte kaartjes ongewijzigd).
  - **Quizlet:** rechtstreeks koppelen kan niet (Quizlet heeft geen openbare API meer, en DocuMind heeft geen internetrecht). Wel overnemen met kopiëren en plakken, in de vorm van Quizlets eigen Import en Export (`study/Quizlet.kt`). Heen en terug op de telefoon: 84 van 84 kaartjes. **Niet getest:** op quizlet.com zelf (account nodig).
  - **Woorden kleuren door de AI verwijderd** (besluit Tartaruzz): zelf een woord een kleur geven blijft.
  - 99 unit + 50 telefoontests, lint 0 fouten.

- [x] 9.4 Vormgeving **Papier** (23-12-2026, keuze Tartaruzz): warm papier met inktblauw, licht en donker, titels in Noto Serif (zit in Android). Regels met dunne lijnen in plaats van kaarten met schaduw; bouwstenen in `ui/Regel.kt`.
  - **Documenten:** Verder lezen met een ronde voorleesknop (één tik), mappen als lijst met aantallen, documenten als regels zonder voorbeeldpagina. Een map opent als eigen scherm; een document dat je daar importeert, komt meteen in die map. Volgorde, weergave (regels of kolommen), mappen beheren en Instellingen staan onder ⋮.
  - **Studeren:** bovenaan hoeveel kaartjes er te doen zijn, één tik om te beginnen.
  - **Weg:** miniaturen (en hun opslag) en "Dynamische kleuren" (past niet bij Papier). De witte rand om de + ook.
  - 99 unit + 50 telefoontests, lint 0 fouten.
- [x] 9.5 **Versie 1.1.0** (versionCode 10), tag `v1.1.0`, GitHub-release met `DocuMind.apk` (23-12-2026, akkoord Tartaruzz). Vier nieuwe schermafbeeldingen in beide README's, alleen openbare documenten.

## Fase 10 – aanbevelingen na versie 1.1.0
*Akkoord Tartaruzz 23-12-2026: alle zeven punten.*
- [x] 10.1 Afkortingen en artikelnummers goed voorlezen, zinnen blijven heel (`Uitspraak.kt`). Eigen uitspraaklijst: Instellingen → Uitspraak van woorden (woord, klinkt als, luisteren).
- [x] 10.2 Openen met / Delen naar DocuMind (`VanBuiten.kt`): alle bestandssoorten, foto's en geselecteerde tekst. Alleen een link: uitleg dat de app geen internet heeft.
- [x] 10.3 Papier fotograferen (`Papier.kt`, `FotoPdf.kt`): camera-app van de telefoon, meer pagina's per document. Tekstherkenning kan nu tegen schaduw (Sauvola). Onder 45 zekerheid gooit de app de tekst weg (gemeten: goede brief 93, te donkere foto 17).
- [x] 10.4 Samenvatting en AI-antwoord laten voorlezen (`LosVoorlezen.kt`), ook met scherm uit en in de meldingen.
- [x] 10.5 Zoeken en AI in één scherm **Zoeken en vragen**, met zoeken op betekenis. "toestemming bouwen" vindt nu het stuk over vergunningvrij bouwen in het Omgevingsbesluit (± 1,5 s, daarvan 1 s zoekmodel laden). Balk onderin: Documenten · Zoeken · **+** · Studeren · Instellingen; + is overal document toevoegen.
- [x] 10.6 Tekst selecteren en kopiëren in "Alleen tekst". Tijdens het voorlezen is tikken nog steeds "hier verder lezen".
- [x] 10.7 PDF met wachtwoord (de app bewaart een kopie zonder wachtwoord). Voorleesbalk toont bij extra grote letters alleen het paginanummer.
- [x] 10.8 Foto bijknippen na het maken (`Bijknippen.kt`, `Uitsnede` in `Papierfoto.kt`; wens Tartaruzz): hoeken en randen verslepen, Opnieuw, Nog een pagina, Klaar. Alleen het gekozen deel komt in het document. Geldt niet voor foto's die je deelt of als bestand kiest.
- [x] 10.9 Document → ⋮ → **Samenvatten** (was "Samenvattingen"; wens Tartaruzz) begint meteen met het hele document als dat hoogstens 12 stappen is (± 3 minuten). Bestaat die samenvatting al, dan gaat die open. Langer: eerst kiezen, met een regel "Eerdere samenvattingen". Geen leesbare tekst: duidelijke melding.
- [x] 10.10 **AI toevoegen** in een paar tikken (`AiToevoegenScherm.kt`; wens Tartaruzz): Downloaden opent de browser met de vaste link, daarna Bestand kiezen (begint in Downloads) en Download verwijderen. Bereikbaar vanaf Instellingen, Zoeken en vragen, een gesprek en Samenvatten. De app houdt geen internetrecht.
  - Getest op de telefoon met de twee echte bestanden (kopie in Downloads): verkeerd bestand geweigerd, AI toegevoegd in 6 s, download verwijderd. De browser vraagt of je wilt downloaden; de 2,6 GB zelf is niet via de browser opgehaald.
- [x] 10.11 **Versie 1.2.0** (versionCode 11), tag `v1.2.0`, GitHub-release met `DocuMind.apk` (23-12-2026, akkoord Tartaruzz). Nieuwe schermafbeeldingen, alleen openbare documenten.
- [x] 10.12 **Versie 1.2.1** (versionCode 12), tag `v1.2.1` (23-12-2026, akkoord Tartaruzz): AI toevoegen linkt naar de Gemma 4 E2B van 14-12-2026 (commit `c6a1202a`, 2,5 GB). Metingen: zie taak 5 hieronder. Wie de oude AI heeft, kan die houden. Op de S22+ vervangen via "Ander model importeren"; de oude staat nog op de pc in `Desktop\app\modellen`.
- Door Tartaruzz getest (23-12-2026): echte brief fotograferen en er vragen over stellen, afbeelding delen met DocuMind, antwoord laten voorlezen.
- Niet getest: uitspraak op gehoor, echte koptelefoon.

## Fase 11 – talen en doorpraten na een samenvatting
*Akkoord Tartaruzz 24-12-2026: antwoord in de taal van de vraag, en de app ook in het Engels.*
- [x] 11.1 **Taal van het antwoord** (`ai/Taal.kt`, zonder model of internet): de taal van de vraag, ook als het document in een andere taal is. Wisselt de vraag van taal, dan wisselt het antwoord mee. Een verzoek ("geef het antwoord in het Engels", "vertaal naar het Arabisch") gaat voor; met "voortaan" blijft dat zo. Zegt een vraag te weinig ("ok?"), dan telt de vorige vraag.
- [x] 11.2 **Samenvatten in de taal van het document.**
- [x] 11.3 **Doorpraten na een samenvatting:** onder de samenvatting staat een vraagveld. Het gesprek begint met de samenvatting en krijgt die ook mee, naast de tekst van het document. Nog een keer vragen vanaf dezelfde samenvatting gaat verder in hetzelfde gesprek.
- [x] 11.4 **Voorlezen in de taal van de tekst:** Nederlands (alex) en Engels (kristin) zitten in de app; andere talen met een stem van de telefoon die zonder internet werkt, anders een melding. Tekstherkenning: Nederlands, Engels, Duits, Frans, Spaans, met automatische keuze.
- [x] 11.5 **App in het Engels:** Engels is de standaard, Nederlands staat ernaast. De app volgt de telefoon; kiezen kan via Instellingen → Taal. Inhoudsopgave en vragen met antwoord herkent de app ook in Engelse documenten (`StructuurBouwer.VERSIE` 9: documenten worden één keer opnieuw ingedeeld).
- [x] 11.6 Fout opgelost (gemeld door Tartaruzz): ingezoomd kon je boven aan het document niet omhoog, en onder aan niet omlaag. Wat de lijst niet meer kan schuiven, verschuift nu de uitsnede (`restSchuiven` in `ViewerScherm.kt`). Nagedaan en getest op de S22+, 2× ingezoomd; knijpen met twee vingers niet.
- [x] 11.7 "Openen met" en "Delen" bieden DocuMind nu ook aan als een app een pdf als onbekend bestand doorgeeft (`application/octet-stream`, `application/x-pdf`). Daardoor staat DocuMind ook bij andere onbekende bestanden in de lijst; wat geen document is, weigert de app met een melding. Getest op de S22+: pdf als onbekend bestand, onzinbestand, en via de app Bestanden.
- [x] 11.8 Engelse boeken: hoofdstukken waarvan de kop op een punt eindigt ("CHAPTER I." met de naam op de volgende regels) krijgen hun volledige naam (`StructuurBouwer.VERSIE` 10). Formules die de AI als LaTeX schrijft (`$dx \times dx$`) komen leesbaar in beeld en in de voorleestekst ("dx × dx", `Gesprekregels.formules`). Getest met *Calculus Made Easy* (Project Gutenberg, 292 pagina's): 21 van de 21 hoofdstukken herkend, samenvatting van 6 pagina's in 35 s, een Duitse vraag kreeg een Duits antwoord met bron. Let op: zolang "zoeken op betekenis" een nieuw boek nog inleest (± 1,5 minuut voor dit boek), geeft een vraag in een andere taal dan het boek "niets gevonden". Een integraalteken kan in de tekst van een pdf als losse letter staan; de AI neemt dat over.
- [x] 11.9 **Versie 1.3.0** (versionCode 13), tag `v1.3.0` (24-12-2026, akkoord Tartaruzz). Beide README's bijgewerkt, Engelse schermafbeeldingen in `README.md` (`screenshots/*-en.png`, boek uit het publieke domein), Reddit-teksten en overzichtsafbeelding vernieuwd (buiten de repo).
- Metingen op de S22+ (24-12-2026, `TaalKwaliteitTest` en `ZintuigenKwaliteitTest`, samen 8 min AI-werk): 17 opdrachten met verzonnen brieven van één pagina. Alle 17 in de juiste taal (16 automatisch gemeten, 1 nagelezen omdat het antwoord te kort was). Het Pools en Turks zijn te volgen maar slordig. Spraak: 3 van 3 Engelse zinnen goed, 2 van 4 Nederlandse zinnen foutloos.
- Met de hand getest op de S22+: Duitse en Engelse brief als afbeelding → tekst → samenvatting in de taal van de brief (13 en 16 s) → doorvragen in het Nederlands, Engels en "in simple German".
- Niet getest: Engelse stem op gehoor, een stem van de telefoon in een andere taal, een echte camerafoto van een brief in een andere taal.

## Fase 12 – updates, telefoonstemmen, zoeken en grote documenten
*Verzoek Tartaruzz 25-12-2026 (12 punten). Alles is gebouwd zonder telefoon of emulator; die was in gebruik. De code staat op branch `fase12`; `main` = versie 1.3.0 + documentatie. Ontwerp: `docs/designs/fase12.md`.*
- [x] 12.1 **Versienummer in de bestandsnaam:** `scripts\uitbrengen.ps1` bouwt, test, controleert en brengt `DocuMind-v<versie>.apk` uit, en zet daarna de Download-knop om. `-Proef` gelukt op de laptop; het deel dat naar GitHub schrijft is nog nooit gebruikt.
- [x] 12.2 **Controleren op updates** (Instellingen, boven Gemaakt door): toont de eigen versie en opent de nieuwste release in de browser.
- [x] 12.3 **Stemmen van de telefoon** (Instellingen → Voorlezen → Stemmen): per taal een stem kiezen en beluisteren, alleen stemmen zonder internet.
- [x] 12.4 **Verder lezen weghalen** met lang drukken; komt terug als je een document opent. Voorlezen telt niet meer als openen.
- [x] 12.5 **Plusknop** is een gewoon vak in de balk, in de hoofdkleur.
- [x] 12.6 **Grote documenten:** een nieuw document wacht niet meer tot een boek helemaal op betekenis is ingelezen; het kortste gaat voor, ook bij tekstherkenning. Zoeken wacht korter op het zoekmodel (porties van 4).
- [x] 12.7 **Zoeken:** elk document met je woorden komt in de lijst (vroeger stopte hij na 300 pagina's, op volgorde van titel), met het totaal per document; melding als documenten nog niet gelezen zijn; gele treffers ook bij "Alleen tekst". Nagerekend met 100 nagemaakte boeken van 800 pagina's op de laptop: 0,3 s.
- [x] 12.8 **README's, CONTRIBUTING, Handleiding:** zoeken in alle documenten staat voorop; fouten uit de Elephant-Goldfish-controle verbeterd.
- [ ] 12.9 **Vreemd geluid bij een boek van 814 pagina's: niet verklaard.** Zie het meetplan hieronder.
- [ ] 12.10 Testen op de telefoon (lijst hieronder), daarna samenvoegen met `main` en versie 1.4.0 uitbrengen (na akkoord).

**Telefoontest, ± 25 min, waarvan ± 12 min wachten op het boek (akkoord Tartaruzz nodig, telefoon was in gebruik):**
1. `connectedDebugAndroidTest` (met de vlag), daarna de release-versie.
2. Balk, tegel, Stemmen, Instellingen en Zoeken: licht, donker, Nederlands, Engels, grote letters.
3. Stemmen: beluisteren, kiezen, document voorlezen, programma uitzetten in Android → de standaardstem leest. Ook op een gewone Samsung proberen; de S22+ heeft LineageOS.
4. Tegel weghalen terwijl er voorgelezen wordt: hij blijft weg.
5. Boek van 814 pagina's toevoegen, en tijdens "zoeken op betekenis" een brief: hoe lang tot de brief klaar is? Zoeken tijdens het rekenen: hoe lang?
6. Android stopt een verwerkingstaak (dataSync) na 6 uur per dag: nakijken of een heel lange scan daarna verdergaat.

**Meetplan voor het geluid.** Wat de code zegt: bij het toevoegen speelt niets geluid af en beide meldingskanalen zijn stil. Mogelijke oorzaken, geen ervan bewezen: spoelgeluid van de telefoon zelf bij zwaar rekenen (± 1000 stukken, ± 10 min GPU), haperend voorlezen als dat tegelijk liep, een geluid van het systeem of een andere app.
1. Zelfgemaakte PDF van 814 pagina's; tijden van elke stap uit Logcat (`DocuMindRAG`).
2. Mediavolume 0 en dan nog een keer met normaal volume. Hoorbaar bij volume 0 = niet uit de luidspreker, dus de telefoon zelf.
3. Met en zonder zoekmodel. Alleen met zoekmodel = het rekenen op de GPU.
4. Ondertussen `dumpsys audio` (wie speelt er af), `dumpsys thermalservice` (warmte), `dumpsys meminfo` en het meldingenlogboek.
5. Is het het rekenen: pauzes tussen porties of rekenen op de processor proberen en opnieuw meten.

**Elephant-Goldfish-controle (25-12-2026):** vier lezers zonder voorkennis keken naar het ontwerp, de README's, de code en de documentatie. Verwerkt: volgorde van het uitbrengscript, terugval bij stemmen, tegel die terugkwam, zoeken na 300 pagina's, melding bij ongelezen documenten, verouderde `docs/ANALYSE.md`, SDK-script, onduidelijke README. Nog open, om over te beslissen:
- Tweede kopie van de sleutel: is die kwijt, dan kan niemand de app ooit nog bijwerken.
- Google controleert vanaf 2027 wereldwijd de maker van apps buiten de Play Store; voor Nederland is nog geen datum bekend.
- Een hogere `StructuurBouwer.VERSIE` gooit alle betekenis-vectoren weg (± 10 min rekenen per groot boek). Beter: vectoren van ongewijzigde stukken bewaren. Doen vóór de eerstvolgende ophoging.
- F-Droid: eerst uitzoeken of de meegeleverde kant-en-klare onderdelen (sherpa-onnx, LiteRT-LM) daar mogen.

## Volgende taak
*Bijgewerkt 25-12-2026. Bij "ga door": begin bij de eerste open taak hieronder (regel in `CLAUDE.md`).*

**Waar we zijn:** versie 1.3.0 is uitgebracht (24-12-2026): app in het Engels en Nederlands, AI in de taal van de vraag, doorpraten na een samenvatting. De repo is openbaar sinds 13-12-2026.

**Wat er vandaag (11-12-2026) gedaan is:** ontwerpreview + opties; optie C gebouwd (zwevende pil, Bibliotheek in Documenten, verder lezen, Studeren-tab, fixes); inhoudsopgave-fout opgelost; eindtest 5.6 (bibliotheken bijgewerkt, temperatuur 0,1, voorlezen-fout opgelost); Kotlin 2.5.0; 5.7 zoeken op betekenis; 5.8 ingebouwde stem. Details bij 5.5b–5.8 hierboven. Telefoon is ingericht: app, AI-model, 3 testdocumenten (verwerkt, structuur v4), meldingen aan, zoekmodel erop (513 vectoren), ingebouwde stem werkt (SherpaTTS staat er nog als reserve). phone-harness 0.3.3 werkt (doctor groen).

**Open taken, in deze volgorde:**

*De Windows-versie staat op pauze (besluit Tartaruzz 12-12-2026), zie `docs/WINDOWS.md`.*

1. [x] **Repo openbaar gezet** (13-12-2026).
2. [x] Voorlezen afmaken (9.2).
3. [x] Studeren vereenvoudigen (9.3).
   - [x] Nieuwe vormgeving Papier (9.4).
4. [x] Fase 10: alle aanbevelingen uit "Doorlichting na versie 1.1.0" (zie hierboven).
5. [x] Versie 1.2.0 uitgebracht (10.11).
   - [x] Nieuwere Gemma 4 E2B (14-12-2026, 2 481 831 936 bytes, sha256 3bbd6af6…7415) vergeleken op de S22+ (23-12-2026, akkoord Tartaruzz; ± 11 min AI-werk). Tests: `AiKwaliteitTest` variant H, `SamenvatKwaliteitTest`, `ZintuigenKwaliteitTest` (nieuw: beeld, spraak, vaste vorm).
     - Vragen: allebei 6/9 goed, dezelfde drie fout; 15,0 s (oud) en 14,7 s (nieuw) per vraag. Beeld 3/3 en vaste vorm goed bij allebei. Spraak ongeveer gelijk: bij allebei 1 van de 4 zinnen foutloos.
     - Taal: oud schreef kapotte woorden ("afvalwaterwater", "samenvatische") en een zin zonder onderwerp; nieuw in deze proef niet. Eén vraag: oud gaf een antwoord dat er niet bij hoorde, nieuw zei eerlijk dat het er niet staat.
     - Samenvatting lange invoer: 22–24 s (oud), 18 s (nieuw). Geheugen: 2,7–2,8 GB (oud), 2,9 GB (nieuw).
   - [x] Overgestapt op die versie in 1.2.1 (10.12).
6. [x] Versie 1.3.0 uitgebracht (11.9).
7. [ ] **Fase 12 testen op de telefoon** (12.9 en 12.10 hierboven). Pas beginnen als Tartaruzz zegt dat de telefoon vrij is.
8. [ ] Tekst selecteren op de PDF-pagina zelf: pas als `androidx.pdf` 1.0 stabiel is.

**Vóór openbaar zetten:**
- [x] Nieuwe, schone repo (12-12-2026): `DocuMind` is opnieuw gemaakt met alleen de opgeschoonde geschiedenis (main + 5 tags). Gecontroleerd: geen van de 53 oude commits is erin te vinden. De oude repo is op 12-12-2026 verwijderd, met toestemming van Tartaruzz.
- [x] README in dezelfde opbouw als TeamCreatorr (12-12-2026); technische uitleg staat nu in `CONTRIBUTING.md`.
- [x] README klaar: logo, schermafbeeldingen, Download-knop, Engels + Nederlands (13-12-2026).
- [x] Persoonsgegevens vlak voor het openbaar zetten nog één keer gecontroleerd op een verse kopie van GitHub, ook in de ingepakte testbestanden: schoon (13-12-2026).

**Nog te melden aan Tartaruzz als dat niet gebeurd is:** het antwoord over wetten.overheid.nl (vervalt) en Colibri (niet toepasbaar) staan in `docs/AANBEVELINGEN.md`.

Tips: logboek zoeken = Logcat-tag `DocuMindRAG`, model = `DocuMindAI`, kwaliteit = `DocuMindKwaliteit`. Telefoon bedienen: bij voorkeur de phone-harness-skill; alternatief `. .\scripts\ui-hulp.ps1` (Tik, Teksten, Foto; knoppen met alleen een pictogram vind je met `Tik content-desc "<naam>"`). Database bekijken: SQL-bestand naar `/data/local/tmp` pushen en `adb shell "run-as nl.documind.app sh -c 'sqlite3 databases/documind.db < /data/local/tmp/k.sql'"` (in Git Bash eerst `export MSYS_NO_PATHCONV=1`).

## Aandachtspunten
- `git user.name` staat op "Notoriouzz" (gecontroleerd 11-11-2026); aanpassen kan met `git config --global user.name "..."`
