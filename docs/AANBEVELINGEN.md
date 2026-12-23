# Aanbevelingen en ideeën voor DocuMind

*Onderzoek van 11-12-2026. Alle licenties, sterren en datums zijn met de GitHub- en Hugging Face-API gecontroleerd, niet overgenomen uit zoekresultaten.*

## Besluiten van Tartaruzz (11-12-2026)

| Aanbeveling | Besluit |
|---|---|
| 1. Quiz/flashcards/mindmaps met gegarandeerde JSON + bronzin-controle | Ja; flashcards door de AI **verwijderd op 23-12-2026** (± 1 op de 4 klopte niet) |
| 2. Zoeken op betekenis (EmbeddingGemma 2) | **Ja** |
| 3. Voorlezen ingebouwd (sherpa-onnx + Piper) | **Ja!** |
| 4. Gemma 4 beeld en audio | **Ja** |
| 5. FSRS-herhaalschema | **Ja** |
| 6. Snowball-stemmer | **Ja** |
| 7. Mindmap via koppen + markmap | Ja; **verwijderd op 23-12-2026** (geen toegevoegde waarde) |
| Wetten.overheid.nl-import | **Nee.** DocuMind is voor álle documenten, niet alleen wetten. Het was bedoeld als extra importbron naast PDF; vervalt. |
| Gemma 4 E4B ("Grondig") | **Nee.** ± 2× trager is een no-go. |
| Samenvatten in lagen | **Ja** |
| Kruiswoordpuzzel | **Nee**, geschrapt (12-12-2026; was nog niet gebouwd) |
| Anki-koppeling | **Nee** (23-12-2026) |
| Tekst selecteren | **Wachten** tot `androidx.pdf` 1.0 stabiel is |
| Colibri | **Niet toepasbaar**, zie hieronder |

### Colibri (gevraagd door Tartaruzz)

[JustVugg/colibri](https://github.com/JustVugg/colibri) (Apache-2.0, ± 56.000 sterren) draait enorme *mixture-of-experts*-modellen (honderden miljarden parameters) op gewone **pc's**. Het deel dat elk woord nodig is, blijft in het werkgeheugen; de "experts" worden pas van de SSD gelezen als het model ze vraagt.

**Waarom niet voor DocuMind:**
- Het is een pc-motor (Linux/Windows/macOS, CUDA/Vulkan), zonder Android-versie. Minimale eis: 8 GB werkgeheugen alleen voor het model en 22 GB schijfruimte voor het kleinste model.
- Zelfs op pc's halen de kleinste modellen ± 6–10 woorden per seconde, en bij grote modellen is de schijf de rem (bijvoorbeeld 0,35 tokens per seconde). Een telefoon heeft tragere opslag, minder vrij geheugen en wordt warm. Het zou véél trager worden dan nu, en trager is voor jou een no-go.
- Het slimme idee erachter (alleen in het geheugen houden wat elk woord nodig is, de rest van de opslag lezen) **gebruikt Gemma 4 E2B al**: de "E" staat voor *effective*. De grote embeddingtabellen (± 1,1 GB) worden direct van de opslag gelezen in plaats van in het werkgeheugen gezet. Daarom past een model van 2,6 GB in ± 2 GB werkgeheugen.
- Grotere mixture-of-experts-modellen zoals `gemma-4-26B-A4B` bestaan als LiteRT-bestand, maar gebruiken per woord ± 4 miljard parameters: trager dan E2B en te groot voor 8 GB.

## Hoe is er gekeken?

Elk idee moest passen bij wat DocuMind is: **een offline studie-app voor (wet)documenten, in het Nederlands, waarbij alles op de telefoon blijft**. De criteria:

| Criterium | Waarom |
|---|---|
| **Licentie** | Apache-2.0, MIT, BSD of CC0 = code of model mag in de app (met naamsvermelding). GPL/AGPL = alleen ideeën, geen code (afspraak in `CLAUDE.md`). Geen licentiebestand = alleen kijken. |
| **Offline** | Werkt zonder internet, geen account, geen Play-services of Firebase. |
| **Onderhoud** | Recent actief; liefst van een grote partij (Google, k2-fsa) of veel gebruikt. |
| **Past het op de S22+?** | 8 GB werkgeheugen, Exynos 2200, nu **Android 17** (LineageOS 24). Het AI-model gebruikt al ± 2,2 GB. |
| **Lui en klein** | Eerst kijken wat we al hebben. Een nieuwe bibliotheek alleen als die echt veel oplevert. |

---

## De zeven sterkste aanbevelingen (in volgorde)

### 1. Quiz, flashcards en mindmaps met "gegarandeerde JSON" (geen nieuwe bibliotheek)

**Wat:** LiteRT-LM (die we al gebruiken) heeft sinds versie 0.19 `ResponseFormat.json(schema)`. Het model *moet* dan geldige JSON teruggeven die precies aan een opgegeven vorm voldoet. Bijvoorbeeld een lijst met `{vraag, antwoord, bronzin, pagina}`. Sinds 0.19 gebeurt dat ook snel op de GPU.

**Waarom sterk:**
- Kleine modellen zoals Gemma 4 E2B maken vaak kapotte JSON (een haakje vergeten of tekst eromheen). Met constrained decoding kan dat niet meer. Zo wordt fase 6 (flashcards, quiz, mindmaps) betrouwbaar in plaats van "meestal goed".
- Idee uit **cardsmith** (offline flashcards uit PDF's): laat het model bij elke kaart een **letterlijke bronzin** geven. De app controleert dan of die zin echt in het fragment staat. Staat hij er niet in, dan wordt de kaart weggegooid. Dat is een simpele en harde controle tegen verzinsels, en het past bij onze bronvermelding "(p. 12)".
- We hebben al een kwaliteitstest (`AiKwaliteitTest`). Daar komt een vragenlijst voor flashcards bij, zodat we verbetering meten in plaats van gokken.

**Kosten:** alleen code. Geen nieuwe bibliotheek.

**Uitkomst (12-12-2026, stap 6.2):** JSON afdwingen bleek op de telefoon traag, omdat het model soms honderden lege regels schrijft. Een vaste regelvorm met `ResponseFormat.regex` is ongeveer twee keer zo snel. De bronzin-controle werkt zoals bedacht.

### 2. Zoeken op betekenis: EmbeddingGemma 2 (één klein extra model, geen nieuwe bibliotheek)

**Wat:** het model `embeddinggemma-2-text-270m` (Apache-2.0, 165 MB, niet afgeschermd, van `litert-community`). Het zet elk tekststuk om in een rij getallen die de *betekenis* vastlegt. LiteRT-LM heeft daar al een `EmbeddingEngine` voor. Er is dus geen nieuwe bibliotheek nodig.

**Waarom sterk:**
- Ons zoeken werkt nu op woorden (BM25). In stap 5.3 vond "adviseert" het woord "adviseur" eerst niet, en synoniemen ("toestemming" ↔ "vergunning") vindt het nooit. Zoeken op betekenis lost dat op.
- De beste aanpak is **hybride**: BM25 (wat we hebben) plus betekenis. De twee ranglijsten voeg je samen met *Reciprocal Rank Fusion*, een paar regels code. Projecten als `axmitk/on-device-rag-android` en `MobiRAG` doen precies dit.
- **Geen vector-database nodig.** We hebben ± 3.000 stukken. Met 256 getallen per stuk (EmbeddingGemma 2 kan inkorten, "Matryoshka") is dat ± 3 MB. Alle stukken langslopen kost dan enkele milliseconden. Opslaan als BLOB in Room volstaat. `sqlite-vec` of `room-vec` voegen bij deze omvang alleen complexiteit toe.
- Het model wordt eenmalig over alle stukken gedraaid op de achtergrond (WorkManager hebben we al), net als de OCR.

**Alternatief:** `granite-embedding-311m-multilingual-r2` (IBM, Apache-2.0, 332 MB), expliciet meertalig. Beide meten we met onze kwaliteitstest, en het beste model wint.

### 3. Voorlezen ingebouwd in de app: sherpa-onnx + Nederlandse Piper-stem

**Wat:** `k2-fsa/sherpa-onnx` (Apache-2.0, ★16,6k, actief; Android-AAR ± 40–55 MB) met de stem **nl_NL "pim"** of **"ronnie"** (Piper, dataset **CC0**, dus helemaal vrij). De stem "mls" is CC-BY 4.0 en mag met naamsvermelding.

**Waarom sterk:**
- Na de reset staat er **geen voorleesprogramma** op je telefoon. DocuMind is nu afhankelijk van een externe app (SherpaTTS, die GPL is en apart geïnstalleerd moet worden). Met sherpa-onnx in de app werkt voorlezen direct na installatie.
- We krijgen dan ook **woordposities**. Daarmee kan de markering per woord in plaats van per zin meelopen (zie 4b.1).
- Dezelfde bibliotheek kan later ook **spraakherkenning** (Whisper), zodat je vragen kunt inspreken.

**Let op (eerlijk):** sherpa-onnx gebruikt voor de uitspraak *espeak-ng*, en die is GPL-3.0. Zolang DocuMind privé blijft, maakt dat niets uit. Wil je de app ooit publiceren, dan moet die regeling opnieuw bekeken worden. Alternatief zonder dit risico: bij de systeem-TTS blijven en de uitleg verbeteren. **Besluit 12-12-2026:** DocuMind is open source onder de GPL-3.0, dus dit is opgelost.

### 4. Gemma 4 kan ook kijken en luisteren (geen extra model)

**Wat:** Gemma 4 E2B is multimodaal: het begrijpt ook **afbeeldingen** en **audio**. Google's eigen app **AI Edge Gallery** (Apache-2.0, ★25,7k) gebruikt dat voor "Ask Image" en "Audio Scribe". LiteRT-LM heeft daarvoor `visionBackend` en `audioBackend`.

**Waarom sterk:**
- **"Vraag over deze pagina"** met de pagina als afbeelding. Handig voor tabellen, schema's en kaarten die onze tekstextractie mist, en voor scans.
- **Vraag inspreken** zonder aparte spraakherkenning: het model hoort de vraag zelf.
- Het zit al in het model dat je hebt. Gebouwd en gemeten op 12-12-2026: zie stap 6.6 in `PROJECT_STATUS.md`.

### 5. Leren met het beste herhaalschema: FSRS

**Wat:** FSRS (Free Spaced Repetition Scheduler), het algoritme dat Anki nu standaard aanbiedt. Volgens het onderzoek van het `open-spaced-repetition`-project heb je ermee minder herhalingen nodig voor hetzelfde onthouden dan met het oude SM-2.

**Advies:** het algoritme is ± 200 regels rekenwerk. De Kotlin-versies op GitHub zijn klein (1–28 sterren); de officiële `FSRS-Kotlin` heeft geen licentiebestand en `FsrsKt` is GPL. Daarom: **zelf schrijven** op basis van de gepubliceerde FSRS-6-formules, met unit tests die de uitkomsten vergelijken met de officiële Python-versie (`py-fsrs`, MIT). Zo hangen we van niemand af en past het precies in Room.

### 6. Beter Nederlands zoeken: de Snowball-stemmer

**Wat:** de Nederlandse stemmer van Snowball (BSD-3, ★901, actief; sinds 3.0 standaard het Kraaij-Pohlmann-algoritme). "vergunningen", "vergunning" en "vergund" worden zo dezelfde stam.

**Stand 11-12-2026: uitgesteld.** Onze FTS-index slaat woorden ongestamd op en we zoeken op woordbegin; Snowball verandert woorden ("gewijzigd" → "wijzig") en vindt dan juist minder. Eerst een gestamde kopie van de index nodig. Zoeken op betekenis (punt 2, gebouwd in 5.7) vangt woordvormen al grotendeels op.

**Waarom:** onze huidige regel ("± 70% van een lang woord") is een noodoplossing. Snowball is het standaardwerk dat ook Lucene en OpenNLP gebruiken. Het is één gegenereerd Java-bestand dat we met bronvermelding in het project kunnen zetten (BSD staat dat toe). Het verbetert de BM25-helft van het hybride zoeken (punt 2).

### 7. Mindmap = inhoudsopgave + markmap

**Stand 12-12-2026: gebouwd in 6.4, zonder markmap.** Zelf getekend in Compose uit dezelfde koppen; een WebView met JavaScript bleek niet nodig.

**Wat:** `markmap` (MIT, ★13,4k, actief) tekent van een Markdown-lijst een interactieve mindmap, offline in een WebView. Alternatief: `mind-elixir-core` (MIT, ★3,2k).

**Waarom lui en sterk:** we hebben de structuur al: koppen (Hoofdstuk › Afdeling › Artikel) staan in de tabel `koppen`. Daarvan maak je in een paar regels Markdown, en markmap tekent de mindmap. Zo heb je **zonder AI** al een werkende mindmap van elk document. De AI kan er later per tak een korte samenvatting bij zetten (via punt 1).

---

## Meer ideeën die goed bij het thema passen

### Wetten rechtstreeks van wetten.overheid.nl halen (beslissing nodig)
De Basiswettenbestand-gegevens (BWB) zijn **open data (CC0)**. Via de SRU-zoekdienst van KOOP haal je de XML op, met de echte artikelstructuur.
- **Voordelen:** altijd de actuele versie, perfecte koppen en artikelen (geen PDF- of OCR-gedoe), en je kunt laten zien **wat er sinds de vorige versie veranderd is**. Inspiratie: `LawCodex/nl` (wetten als Markdown) en `lexifina/netherlands-law` (één commit per wetswijziging). Die hebben geen duidelijke licentie, dus we kijken er alleen naar.
- **Nadeel:** dit gebruikt internet (alleen bij importeren, door jou gestart). Dat botst mogelijk met "offline, geen cloud". **Dat is jouw keuze.**

### Een "grondige" modus met Gemma 4 E4B
`gemma-4-E4B-it` (Apache-2.0, 3,66 GB). Op MMLU-Pro scoort het 69,4% tegen 60,0% voor E2B. Het is wel ± 2× trager (gemeten op een S26 Ultra: 22 tegen 52 tokens per seconde) en heeft meer geheugen nodig, wat krap is met 8 GB. Idee: in Instellingen kiezen tussen "Snel (E2B)" en "Grondig (E4B)", en eerst met `AiKwaliteitTest` meten of het op de S22+ het geheugen waard is.

### Lange documenten samenvatten in lagen
Het model kan ± 8.000 tokens tegelijk lezen; het Omgevingsbesluit is veel groter. Aanpak: eerst per artikel of afdeling samenvatten, daarna die samenvattingen per hoofdstuk, en daarna het hele document ("map-reduce"). Onze koppenstructuur maakt de indeling gratis. Op de achtergrond met een melding, zoals de OCR.

### Kruiswoordpuzzel (geschrapt 12-12-2026)
Het algoritme van `Crossword-Layout-Generator` (MIT): woorden op een raster leggen met zoveel mogelijk kruisingen. Dat is klein genoeg om zelf in Kotlin te schrijven. Woorden komen uit je markeerwoorden en flashcards; de AI maakt de omschrijvingen via punt 1.

### Samenwerken met Anki
Wie al Anki gebruikt, kan flashcards naar **AnkiDroid** sturen via de officiële AnkiDroid-API (ContentProvider). Dat is koppelen, geen code overnemen (AnkiDroid zelf is GPL). De lichtste versie: export als CSV, die Anki kan importeren.

### Tekst selecteren in de PDF
De Jetpack-bibliotheek `androidx.pdf` (1.0.0-beta01) heeft tekstselectie en aantekeningen. **Advies: nu niet overstappen.** Onze eigen viewer heeft voorlezen, markeren en leesmodus. Wel opnieuw bekijken als `androidx.pdf` 1.0 stabiel is, of alleen tekstselectie zelf toevoegen met `PdfRenderer.Page.getTextContents()` (hebben we al).

---

## Doorlichting na versie 1.1.0 (23-12-2026)

**Alle acht punten zijn gebouwd (23-12-2026), zie fase 10 in `PROJECT_STATUS.md`.** Alleen selecteren op de PDF-pagina zelf wacht nog op `androidx.pdf` 1.0.

Gekeken naar: import, verwerking, voorlezen, zoeken/ophalen, achtergrondtaken, alle hoofdschermen met lettergrootte 200%, en wat er buiten de app verandert. Geen fout gevonden waardoor gegevens verloren gaan.

| # | Wat | Waarom (gezien of gemeten) | Omvang |
|---|---|---|---|
| 1 | **Afkortingen goed voorlezen** ("art.", "nr.", "Stb.", "m2", "lid") | `Voorleestekst.zinnen` knipt een zin na zo'n punt, dus midden in "nr. IenM/…". De Nederlandse woordenlijst van espeak-ng kent "art.", "Stb." en "m2" niet. Daarna: eigen uitspraaklijst. | Klein |
| 2 | **Openen met / Delen naar DocuMind** | De telefoon biedt DocuMind nu niet aan bij een PDF (gecontroleerd). | Klein |
| 3 | **Papier fotograferen en voorlezen** | Camera-app van de telefoon + de OCR die er al is; geen nieuwe bibliotheek. | Middel |
| 4 | **Samenvatting en antwoord laten voorlezen** | De stem leest nu alleen documentpagina's. | Middel |
| 5 | **Zoeken + AI in één scherm, met zoeken op betekenis** | "toestemming bouwen" vindt in Zoeken niets in het Omgevingsbesluit; de AI gebruikt het zoekmodel al wel. | Middel |
| 6 | **Tekst selecteren in de leesmodus** | Kan nu al met `SelectionContainer` (zoals in de chat). Op de PDF-pagina zelf wachten op `androidx.pdf` 1.0 (nu 1.0.0-beta01). | Klein |
| 7 | **PDF met wachtwoord openen** | Wordt nu geweigerd. Eerst uitzoeken of `PdfRenderer` het wachtwoord aanneemt. | Klein |
| 8 | **Kleinigheden** | Voorleesbalk breekt "Pagina 40" af bij 200% letters. | Klein |

**Van buiten:** Google wil in 2027 wereldwijd dat makers van apps zich laten controleren, ook buiten de Play Store. Zonder controle moeten gebruikers een omweg volgen met een dag wachttijd. Een gratis hobby-account geldt voor hoogstens 20 toestellen. Keuze van Tartaruzz (kost mogelijk een identiteitsbewijs en geld); nog niets doen. Bronnen: [Android Developers Blog](https://android-developers.googleblog.com/2026/03/android-developer-verification.html), [Google-hulp](https://support.google.com/android-developer-console/answer/16561738).

**Niet doen:** meer AI-functies, een nieuwe stem (geen betere Nederlandse, vrije stem gevonden in één zoekronde), sherpa-onnx 2.x.

## Projecten om van te leren

| Project | Licentie | ★ | Laatst actief | Wat we eraan hebben |
|---|---|---|---|---|
| [google-ai-edge/gallery](https://github.com/google-ai-edge/gallery) | Apache-2.0 | 25,7k | 12-2026 | Officiële voorbeeld-app van Google: modelbeheer, beeld/audio, Prompt Lab, "skills". Code mag (met naamsvermelding). |
| [google-ai-edge/LiteRT-LM](https://github.com/google-ai-edge/LiteRT-LM) | Apache-2.0 | 7,1k | 12-2026 | Onze AI-bibliotheek. Nieuwste versie 0.20.2 (wij: 0.19.1). |
| [k2-fsa/sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) | Apache-2.0 | 16,6k | 12-2026 | Voorlezen en spraakherkenning, offline. |
| [dineshsoudagar/local-llms-on-android](https://github.com/dineshsoudagar/local-llms-on-android) | MIT | 534 | 12-2026 | LiteRT, ONNX en GGUF naast elkaar, PDF-vragen, vertaler. Goed om te vergelijken. |
| [NSTiwari/EmbeddingGemma-2-on-Android](https://github.com/NSTiwari/EmbeddingGemma-2-on-Android) | Apache-2.0 | 1 | 11-2026 | Klein voorbeeld van `EmbeddingEngine` (punt 2). |
| [LucknowAI/loki_llm](https://github.com/LucknowAI/loki_llm) | MIT | 8 | 12-2026 | RAG met agent (Flutter en llama.cpp), voor ideeën. |
| [umarpazir11/pocketsage](https://github.com/umarpazir11/pocketsage) | geen bestand | 14 | 05-2026 | Bijna dezelfde opzet als DocuMind (Gemma 4 E2B en LiteRT-LM). Alleen kijken. |
| [axmitk/on-device-rag-android](https://github.com/axmitk/on-device-rag-android) | geen bestand | 0 | 11-2026 | Cursus hybride zoeken (BM25 + embeddings). Alleen kijken. |
| [devsu88/pocket-rag](https://github.com/devsu88/pocket-rag) | geen bestand | 0 | 12-2026 | OCR en RAG over foto's en PDF's. Alleen kijken. |
| [markmap/markmap](https://github.com/markmap/markmap) | MIT | 13,4k | 12-2026 | Mindmap van Markdown (punt 7). |
| [SSShooter/mind-elixir-core](https://github.com/SSShooter/mind-elixir-core) | MIT | 3,2k | 11-2026 | Alternatief voor de mindmap, bewerkbaar. |
| [snowballstem/snowball](https://github.com/snowballstem/snowball) | BSD-3 | 901 | 12-2026 | Nederlandse stemmer (punt 6). |
| [MichaelWehar/Crossword-Layout-Generator](https://github.com/MichaelWehar/Crossword-Layout-Generator) | MIT | 86 | 04-2025 | Algoritme voor de kruiswoordpuzzel. |
| [readest/readest](https://github.com/readest/readest) | AGPL-3.0 | 27,2k | 12-2026 | Sterke lees-app (markeringen exporteren, voorlezen, notities). **Alleen ideeën.** |
| [ankidroid/Anki-Android](https://github.com/ankidroid/Anki-Android) | GPL-3.0 | 12,4k | 12-2026 | Koppelen via de API mag; code niet overnemen. |
| [woheller69/ttsEngine](https://github.com/woheller69/ttsEngine) (SherpaTTS) | GPL-3.0 | 829 | 07-2026 | Jouw huidige voorleesprogramma, als aparte app. Geen code overnemen. |

---

## Bewust *niet* doen (en waarom)

| Idee | Waarom niet |
|---|---|
| Een tweede AI-motor (llama.cpp/GGUF, ONNX) | Dubbel onderhoud. LiteRT-LM draait Gemma 4 al op de GPU van de S22+ (gemeten: 8–10 woorden per seconde). |
| Vector-database (sqlite-vec, room-vec, ObjectBox) | Bij ± 3.000 stukken is "alles langslopen" snel genoeg. Pas bij tienduizenden stukken opnieuw bekijken. |
| `sqlite-vector` (sqliteai) | Commerciële licentie nodig. |
| Vosk (Nederlands model) | Het Nederlandse model is CC BY-NC-SA (niet-commercieel). |
| Fietje 2 / GEITje (Nederlandse modellen) | Fietje 2 is MIT, maar er is geen LiteRT-versie en het is gebaseerd op het oudere Phi-2. Gemma 4 E2B (2026) is naar verwachting minstens zo goed in het Nederlands; meten kan met onze kwaliteitstest. |
| ML Kit | Al afgewezen: Play-services. |
| Code uit GPL/AGPL-projecten (Readest, SherpaTTS, AnkiDroid, `litertlm-kmp`) | Afspraak: alleen ideeën. |

---

## Voorgestelde volgorde

1. **5.6 afronden:** eindtest fase 5 op Android 17, versie 0.6.0. Daarbij LiteRT-LM bijwerken naar 0.20.x (lint meldt ook andere updates).
2. **5.7 (nieuw): hybride zoeken** met EmbeddingGemma 2 en de Snowball-stemmer (aanbevelingen 2 en 6). Meten met `AiKwaliteitTest`.
3. **Fase 6, studiefuncties:**
   1. Samenvatten in lagen.
   2. Flashcards met JSON en bronzin-controle, plus FSRS (1 en 5).
   3. Quiz.
   4. Mindmap via de koppen en markmap (7).
   5. ~~Kruiswoordpuzzel~~ (geschrapt 12-12-2026).

4. **Fase 6b (optioneel):** voorlezen ingebouwd met sherpa-onnx (3), vraag over een pagina-afbeelding of ingesproken vraag (4), de modus "Grondig" met E4B.
5. **Fase 7, optimalisatie:** geheugen (± 330–460 MB zonder model; 2,2 GB met), opstarttijd, accu.

Beslissingen die bij jou liggen:
- wetten.overheid.nl gebruiken (internet bij importeren);
- sherpa-onnx inbouwen (± 40–55 MB extra, en espeak-ng is GPL);
- de modus "Grondig" met E4B (3,7 GB extra download).

---

## Bronnen

- LiteRT-LM releases: <https://github.com/google-ai-edge/LiteRT-LM/releases> (v0.20.2, 09-12-2026), Kotlin-API: `EmbeddingEngine.kt`, `ResponseFormat.kt` in `kotlin/java/com/google/ai/edge/litertlm/`
- LiteRT-release van oktober (constrained decoding, EmbeddingGemma 2): <https://developers.google.com/edge/litert/releases/litert_oct>
- Modellen: <https://huggingface.co/litert-community/embeddinggemma-2-text-270m-litert-lm>, <https://huggingface.co/litert-community/granite-embedding-311m-multilingual-r2>, <https://huggingface.co/litert-community/gemma-4-E4B-it-litert-lm>
- Gemma 4 E4B tegen E2B: <https://dev.to/rahul_patwa_f99f19cd1519b/gemma-4-on-android-complete-developer-guide-to-on-device-ai-f5b>
- AI Edge Gallery (Agent Skills, Ask Image, Audio Scribe): <https://developers.googleblog.com/bring-state-of-the-art-agentic-skills-to-the-edge-with-gemma-4/>
- Piper-stemmen (licenties in de MODEL_CARD): <https://huggingface.co/rhasspy/piper-voices/tree/main/nl/nl_NL>
- sherpa-onnx en de licentie van espeak-ng: <https://github.com/k2-fsa/sherpa-onnx>, <https://github.com/mmaudet/piper-rn-poc>
- FSRS: <https://github.com/open-spaced-repetition/awesome-fsrs>
- cardsmith (bronzin-controle): <https://dev.to/arthur031221/cardsmith-offline-flashcards-from-your-own-pdfs-checked-against-the-source-1709>
- BWB / wetten.overheid.nl: <https://github.com/LawCodex/nl>, <https://github.com/lexifina/netherlands-law>
- Snowball (Nederlands, Kraaij-Pohlmann): <https://snowballstem.org/algorithms/kraaij_pohlmann/stemmer.html>
- androidx.pdf: <https://developer.android.com/jetpack/androidx/releases/pdf>
- Vosk-licenties: <https://github.com/alphacep/vosk-api>
- Fietje: <https://github.com/BramVanroy/fietje-2>, <https://arxiv.org/html/2412.15450v1>
