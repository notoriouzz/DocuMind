# DocuMind voor Windows: vooronderzoek

> **Op pauze (besluit Tartaruzz 12-12-2026).** Voorwaarde was: 68 pagina's samenvatten in ± 5 minuten. Deze laptop doet er met het betere model ± 40 minuten over (doorgerekend). Het kan weer op tafel met een pc met NVIDIA-kaart, of als het op de achtergrond mag duren.

*Onderzoek van 12-12-2026, op verzoek van Tartaruzz. Nog niets gebouwd. Wat gemeten is staat er als "gemeten"; de rest komt uit bronnen of is een schatting.*

## Conclusie

Haalbaar: een echt Windows-programma (`.exe`) dat volledig offline werkt. De AI wordt op deze laptop duidelijk beter dan op de telefoon, maar niet sneller. Lange documenten moeten op de achtergrond of 's nachts. Het niveau van een online AI wordt het niet.

## De laptop

Intel i7-1165G7 (4 kernen), 16 GB werkgeheugen (gesoldeerd, dus niet uit te breiden), ingebouwde Intel Iris Xe, geen NVIDIA-kaart, 172 GB vrij op de schijf. **Het werkgeheugen is de grens:** met de gewone programma's open was er maar ± 4 GB vrij.

## Gemeten op de laptop

Zelfde opdracht als op de telefoon: 7.000 tekens toelichting bij hoofdstuk 11 van het Omgevingsbesluit. llama.cpp, modellen in Q4_K_M, één stuk tekst per model. Het is dus een indicatie, geen kwaliteitstest.

| | Samenvatting van het stuk | Lezen | Schrijven | Inhoud (nagelezen met de wettekst) |
|---|---|---|---|---|
| Telefoon, Gemma 4 E2B (eerder gemeten) | ± 14 s | | | ± 1 op de 4 kaartjes fout |
| Qwen3.5 4B, processor | 72 s | 38 tokens/s | 8,8 tokens/s | 1 punt zegt het omgekeerde van de wet |
| Qwen3.5 4B, Intel-chip (Vulkan) | 29 s | 123 tokens/s | 12,3 tokens/s | zelfde fout |
| **Qwen3.5 9B, Intel-chip (Vulkan)** | **49 s** | 97 tokens/s | 7,2 tokens/s | 1 punt onnauwkeurig; 5 van 6 kaartjes goed, 1 noemt de verkeerde wet |

- De Intel-chip leest 3 tot 5 keer zo snel als de processor: dus Vulkan gebruiken.
- Doorgerekend met het 9B-model: 68 pagina's ± 40 minuten, 417 pagina's ± 4 uur. **Niet getest.**
- Het 9B-model nam ± 6 GB in. Samen met LM Studio en de andere programma's bleef er bij een eerdere poging met 4B maar 0,5 GB over. De app moet dus vooraf het vrije geheugen controleren en het model na gebruik uitladen.

## AI-model

Kies per pc, de app stelt zelf voor wat past:

| Pc | Model | Grootte |
|---|---|---|
| 8 GB | Qwen3.5 4B of Gemma 4 E4B | 3–5 GB |
| **16 GB (deze laptop)** | **Gemma 4 12B QAT** of Qwen3.5 9B | 7 / 5,6 GB |
| 16 GB, andere programma's dicht | Gemma 4 26B A4B in 3 bits (mixture-of-experts: groot, maar rekent per woord met ± 4B) | 11,4 GB |
| 32 GB of NVIDIA-kaart met 16–24 GB | Qwen3.6/3.8 27B, Gemma 4 31B, Qwen4 35B-A3B | 17 GB en meer |

Alle genoemde Gemma 4- en Qwen-modellen waarvan de kaart is bekeken (Gemma 4 E4B/12B/26B, Qwen3.5 9B, Qwen4 35B) zijn Apache-2.0. De grote broers (Qwen3.6 27B, Gemma 4 31B) staan volgens [DataNorth](https://datanorth.ai/blog/which-ai-models-are-actually-good-at-dutch) hoog op de Nederlandse ranglijst van EuroEval; voor 9B en 12B is geen Nederlandse score gevonden. **Zelf vergelijken dus**, vóór de keuze.

## Een groter model dan er eigenlijk past

| Project | Wat het doet | Voor deze laptop |
|---|---|---|
| [llama.cpp](https://github.com/ggml-org/llama.cpp) (MIT, 139k sterren) | Standaardmotor; werkt op processor, Intel, AMD en NVIDIA | **Ja, hoofdmotor.** Experts van de SSD lezen is nog een open voorstel ([PR 25294](https://github.com/ggml-org/llama.cpp/pull/25294)) |
| [Colibri](https://github.com/JustVugg/colibri) (Apache-2.0, 56k sterren) | Laadt alleen de nodige "experts" van de SSD; kan nu ook middelgrote modellen en Intel-chips | **Proberen als tweede motor.** Qwen3.6-35B start vanaf 10 GB, loopt goed vanaf 20 GB. 6–10 tokens/s op een pc met 64 GB; hier trager. Reuzenmodellen (284B+) halen ± 0,5 tokens/s op een [laptop met 64 GB](https://github.com/sadanbermudez/moe-offload-lab): onbruikbaar voor samenvatten |
| [Basalt](https://github.com/jesdga95/basalt) (MIT, 6,4k sterren) | Snelle motor voor NVIDIA Blackwell | **Nee:** eist een RTX 50-kaart (of DGX/RTX Spark) |
| [KTransformers](https://github.com/kvcache-ai/ktransformers) (Apache-2.0) | Verdeelt grote modellen over videokaart en veel werkgeheugen | Nee: bedoeld voor zware pc's |
| [AirLLM](https://github.com/lyogavin/airllm) (Apache-2.0) | Leest het model laag voor laag van de schijf | Nee: leest bij elk woord vrijwel het hele model opnieuw |
| [PowerInfer](https://github.com/Tiiny-AI/PowerInfer) (MIT) | Veelgebruikte delen op de videokaart | Nee: gericht op een losse videokaart, sinds mei 2026 stil |
| Bonsai 27B (1,58 bit, 7,9 GB), Inkling 2 Mini (2 bits, 8,5 GB) | Sterk verkleinde grote modellen | Twijfel: een tester kreeg onzin uit de 2-bitsversie van Inkling, en de vorige Bonsai zakte voor vertalen. Alleen als proef |

Een groter model in minder bits is niet vanzelf beter. Meten met dezelfde tekst.

## Bouwtechniek

| | Route A: Kotlin + Compose Desktop | Route B: C# + WinUI 3 | Route C: Tauri (webtechniek) |
|---|---|---|---|
| Hergebruik van deze app | **Veel:** zelfde taal en schermtechniek; 5.500 van de 13.000 regels hebben geen Android-code, de rest deels aan te passen | Niets, alles opnieuw | Niets, alles opnieuw |
| Uiterlijk | Zelfde als de app | Het meest "Windows" | Web |
| `.exe`/installatie | Ja, ingebouwd (exe en msi) | Ja | Ja |
| Nadeel | Iets groter programma (neemt Java mee) | Twee losse programma's onderhouden | Derde taal erbij |

**Advies: route A.** Lezers voor Word en e-boeken, hoofdstukken herkennen, zoeken, flashcards, quiz en mindmap bestaan al in Kotlin. Nieuw nodig: PDF tonen en maken (PDFBox of PDFium), tekstherkenning (Tesseract voor Windows) en de AI-motor (llama.cpp als los proces ernaast). Room, Navigation, sherpa-onnx en LiteRT-LM hebben ook een versie voor de pc.

## Gereedschap

**Nodig**
- JDK 25 van Eclipse Temurin (`EclipseAdoptium.Temurin.25.JDK`): de Java van Android Studio mist `jpackage`, dat de `.exe` maakt.
- [compose-kit](https://github.com/Meet-Miyani/compose-skill) (MIT): vaardigheden voor Compose, ook voor desktop.
- llama.cpp (Vulkan-versie, 37 MB): komt in het programma zelf.

**Handig, later**
- [winappcli](https://github.com/microsoft/winappCli) van Microsoft (MIT): inpakken, ondertekenen en Windows-schermen testen.

**Is er al:** UI/UX Pro Max, context7, superpowers, schermbediening (computer-use), LM Studio en llmfit (modellen uitproberen), Android Studio.

**Niet nodig bij route A:** Visual Studio, .NET SDK, Microsofts `winui`-plugin, C#-hulpmiddelen, Ollama.

Community-plugins eerst nalezen vóór installatie: ze kunnen opdrachten uitvoeren.

## Lijkt erop

[Marginloom](https://github.com/mjbernal-collab/marginloom) (offline studie-app voor Windows, geen licentie: alleen ideeën), [Cortex](https://github.com/PndaMan/cortex) en [notebookllm-minus](https://github.com/HotOpenSourcing/notebookllm-minus). Code alleen overnemen na controle van de licentie.

## Voorgestelde volgorde

1. **Modelproef:** Gemma 4 12B en Gemma 4 26B A4B naast Qwen3.5 9B, op dezelfde hoofdstukken, andere programma's dicht. Downloads: 7 + 11,4 GB.
2. Ontwerp: wat moet de Windows-versie kunnen en hoe ziet het eruit.
3. Klein begin: venster, document openen, één samenvatting, als echte `.exe`.
4. Daarna de rest van de functies overzetten.
