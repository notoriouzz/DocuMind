# DocuMind 📄

**Lees, doorzoek en beluister je documenten, en stel er vragen over aan een AI op je telefoon. Volledig offline.**

[![Licentie](https://img.shields.io/badge/Licentie-GPL--3.0-blue)](LICENSE)
[![Platform](https://img.shields.io/badge/Platform-Android%2016%2B-3DDC84)](#installeren)
[![Taal](https://img.shields.io/badge/Taal-Kotlin-7F52FF)](#)
[![Status](https://img.shields.io/badge/Status-in%20ontwikkeling-E0A030)](PROJECT_STATUS.md)

> **English:** DocuMind is an offline Android app (Dutch interface) to import, search, read aloud and study PDF, Word and other text documents, with an on-device AI model that answers questions with page references. No account, no internet permission, no Google Play services. Licensed under GPL-3.0.

---

## Functies

- **PDF, Word en meer.** Importeer PDF, Word (docx en doc), OpenDocument, RTF, tekst, Markdown, HTML en e-boeken (epub). Alles wat geen PDF is, zet de app op je telefoon zelf om.
- **Vragen over je documenten.** Stel een vraag over één document of over alles tegelijk. De AI draait op je telefoon en zet bij het antwoord op welke pagina het staat; tik op de bron om die pagina te openen. Een AI kan zich vergissen, dus controleer belangrijke antwoorden.
- **Vraag over deze pagina.** De AI bekijkt de pagina zelf, ook de tabellen, figuren en foto's, en beantwoordt je vraag erover.
- **Vraag inspreken.** Tik op de microfoon en stel je vraag hardop. De app schrijft hem uit, zodat je hem kunt nakijken voordat je hem verstuurt.
- **AI-chat.** Gewoon een gesprek voeren kan ook. Gesprekken worden bewaard op je telefoon.
- **Samenvatten.** Vink aan welke hoofdstukken je wilt, of kies pagina's, en geef de samenvatting een eigen naam. Je leest eerst de korte versie en klapt daaronder de uitgebreide open.
- **Flashcards.** De AI maakt kaartjes van de hoofdstukken of pagina's die je kiest, met de zin uit het document erbij. Je kunt ze aanpassen. Bij het oefenen bepaalt de app wanneer je een kaartje weer ziet. Staan er al vragen met antwoorden in je document, dan neemt de app die letterlijk over.
- **Quiz.** Meerkeuzevragen over je flashcards, met meteen de uitslag, de bron en een score.
- **Mindmap.** Zie de opbouw van een document als uitklapbare kaart en spring vanaf elk onderdeel naar de pagina.
- **Zoeken in alles.** Zoek in de tekst van al je documenten tegelijk. De treffers worden geel gemarkeerd op de pagina.
- **Zoeken op betekenis.** Met een klein extra zoekmodel vindt de AI ook tekst die hetzelfde zegt in andere woorden.
- **Voorlezen.** Een ingebouwde Nederlandse stem leest je document voor. Het woord dat je hoort wordt gemarkeerd, zodat je kunt meelezen. Je kiest zelf de snelheid.
- **Gescande pagina's.** Staat er alleen een foto van de tekst in de PDF, dan herkent de app de tekst zelf (OCR).
- **Inhoudsopgave.** DocuMind herkent hoofdstukken, paragrafen en artikelen, zodat je er direct naartoe springt.
- **Leesmodus.** Kies wit, beige of nacht als paginakleur, of lees alleen de tekst in je eigen lettergrootte.
- **Bladwijzers, notities en markeerwoorden.** Geef belangrijke woorden in het hele document een kleur, of laat de AI ze kiezen, en deel je notities als tekst.
- **Ordenen.** Mappen, tags, favorieten en een kaart "Verder lezen" die je terugbrengt naar waar je was.
- **Licht en donker thema.**

**Gepland:** een koppeling met Anki, na versie 1. In [PROJECT_STATUS.md](PROJECT_STATUS.md) lees je hoe ver het is.

## Installeren

Je hebt een telefoon nodig met **Android 16 of nieuwer** en een 64-bits ARM-processor. Voor de AI is ± 8 GB werkgeheugen aan te raden. DocuMind is getest op een Galaxy S22+.

Er is nog geen kant-en-klare download. Tot die tijd bouw je de app zelf op een Windows-pc met [Android Studio](https://developer.android.com/studio):

1. Download deze repository en open PowerShell in de map.
2. Haal de voorleesstem op, bouw de app en zet hem op je telefoon (aangesloten met USB-foutopsporing aan):
   ```powershell
   powershell -ExecutionPolicy Bypass -File scripts\haal-stem.ps1
   powershell -ExecutionPolicy Bypass -File scripts\build.ps1
   powershell -ExecutionPolicy Bypass -File scripts\installeer-app.ps1
   ```
3. Open **DocuMind** en tik op **+** om je eerste document te importeren.

**Bijwerken:** installeer de nieuwe versie over de oude heen. Je gegevens blijven staan.

### AI-modellen toevoegen

De modellen zitten niet in de app. Download ze op je telefoon en importeer ze daarna in DocuMind. Zonder modellen werkt alles behalve de AI.

| Model | Waarvoor | Grootte | Importeren via |
|---|---|---|---|
| [`gemma-4-E2B-it.litertlm`](https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm) | Vragen en chat | 2,6 GB | Instellingen → AI-model |
| [`embeddinggemma-2-text-270m.litertlm`](https://huggingface.co/litert-community/embeddinggemma-2-text-270m-litert-lm) | Zoeken op betekenis (optioneel) | 165 MB | Instellingen → Zoeken op betekenis |

## Privacy

DocuMind heeft geen account, geen internetrecht, geen advertenties en geen tracking. Je documenten, vragen en notities worden op je telefoon verwerkt en bewaard. De app verstuurt zelf niets; delen gebeurt alleen als jij op delen tikt. De microfoon gaat alleen aan als jij op de microfoonknop tikt, en de opname wordt niet bewaard.

DocuMind doet niet mee met de back-up van Android, zodat je documenten niet in een cloud terechtkomen. Verwijder je de app of neem je een andere telefoon, dan gaan je documenten, kaartjes en gesprekken in DocuMind dus niet mee. Bewaar je originele bestanden zelf.

## Steun en meehelpen

Vind je de app fijn? Je kunt me op een koffie trakteren via [Ko-fi](https://ko-fi.com/tartaruzz). Iets gevonden dat niet werkt? Open een issue in deze repository. Wil je meebouwen, lees dan [CONTRIBUTING.md](CONTRIBUTING.md).

## Licentie

© 2026 Tartaruzz. DocuMind is open source onder de [GNU General Public License v3.0](LICENSE). Je mag de app gebruiken, aanpassen en verspreiden, zolang je een versie die je verspreidt ook onder de GPL-3.0 beschikbaar maakt, met de broncode. De gebruikte onderdelen staan in [docs/LICENTIES.md](docs/LICENTIES.md) en in de app onder **Instellingen → Open-source onderdelen**.
