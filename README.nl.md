<p align="center">
  <img src="docs/logo.svg" width="120" alt="Logo van DocuMind">
</p>

<h1 align="center">DocuMind</h1>

<p align="center"><b>Doorzoek al je documenten tegelijk, laat ze voorlezen en stel er vragen over aan een AI op je telefoon. Volledig offline.</b></p>

<p align="center">
  <a href="LICENSE"><img src="https://img.shields.io/badge/Licentie-GPL--3.0-blue" alt="Licentie: GPL-3.0"></a>
  <a href="#installeren"><img src="https://img.shields.io/badge/Platform-Android%2016%2B-3DDC84" alt="Platform: Android 16 of nieuwer"></a>
  <a href="app/src/main/java/nl/documind/app"><img src="https://img.shields.io/badge/Taal-Kotlin-7F52FF" alt="Taal: Kotlin"></a>
  <a href="https://github.com/notoriouzz/DocuMind/releases/download/v1.4.0/DocuMind-v1.4.0.apk"><img src="https://img.shields.io/badge/Download-APK-2EE6C8" alt="Download de APK"></a>
</p>

<p align="center"><a href="README.md">English</a> · <b>Nederlands</b></p>

---

Je weet dat je het ergens gelezen hebt, maar in welk document? DocuMind leest de volledige tekst van alles wat je toevoegt, ook van scans en gefotografeerde brieven, en doorzoekt alles tegelijk. Dat gebeurt op je telefoon: de app heeft geen toestemming voor internet.

## Functies

**Terugvinden**
- **Zoek in al je documenten.** Typ een of meer woorden en zie in welke documenten ze staan, op welke pagina en in welke zin. Het begin van een woord is genoeg, en hoofdletters en accenten maken niet uit. Tik op een resultaat om de pagina te openen, met je woorden in het geel.
- **Zoeken op betekenis** (optioneel, 165 MB). [Slimmer zoeken](#ai-toevoegen-optioneel) vindt ook stukken die hetzelfde zeggen in andere woorden of in een andere taal.
- **Stel een vraag** (optioneel, 2,5 GB). De AI op je telefoon antwoordt vanuit je documenten en noemt de pagina. Tik op de bron om die te openen.

**Lezen**
- **Veel soorten bestanden.** PDF, Word, OpenDocument, RTF, tekst, Markdown, HTML, e-boeken (epub) en foto's. Open of deel ze naar DocuMind vanuit je mail of browser. PDF's met een wachtwoord werken ook: DocuMind vraagt erom en bewaart daarna een eigen kopie **zonder wachtwoord** op je telefoon. Deel je het document vanuit de app, dan gaat die kopie mee. Je originele bestand verandert niet.
- **Papier en scans.** Fotografeer een brief, knip hem bij en laat hem voorlezen. De app herkent ook de tekst op gescande pagina's (OCR), in het Nederlands, Engels, Duits, Frans en Spaans.
- **Voorlezen.** Ingebouwde stemmen voor Nederlands en Engels lezen voor en markeren het woord dat je hoort. Het gaat door met het scherm uit, slaat kop- en voetteksten over en heeft een slaaptimer. Tik op een zin om daar verder te gaan, of ga met één tik verder vanaf het beginscherm. Ook samenvattingen en antwoorden van de AI worden voorgelezen, en je kunt de uitspraak van een woord verbeteren.
- **Inhoudsopgave.** Spring direct naar een hoofdstuk, paragraaf of artikel.
- **Prettig lezen.** Wit, beige of nacht als paginakleur, of alleen de tekst in je eigen lettergrootte, die je ook kunt selecteren en kopiëren. De app heeft een licht en een donker thema.
- **Aantekeningen en ordenen.** Bladwijzers, notities, gekleurde woorden, mappen, tags en favorieten.

**Vragen aan de AI** (hiervoor is de AI-download nodig)
- **Over één document of allemaal.** De AI antwoordt met de paar stukken die het best bij je vraag passen. Wil je alles over een onderwerp zien, gebruik dan zoeken.
- **Over één pagina.** De AI bekijkt ook tabellen, figuren en foto's. Bij grote tabellen mist hij soms iets.
- **In jouw taal.** Je krijgt antwoord in de taal van je vraag, ook als het document in een andere taal is. Vraag je over al je documenten tegelijk, dan is daar Slimmer zoeken voor nodig.
- **Met je stem.** Spreek je vraag in en kijk hem na voordat je hem verstuurt.

**Studeren**
- **Samenvattingen** (hiervoor is de AI-download nodig) van een kort document met één tik, of van de hoofdstukken of pagina's die je kiest, in de taal van het document. Direct onder de samenvatting kun je verder vragen.
- **Flashcards** die je zelf schrijft, of uit vragen en antwoorden die al in je document staan. De app bepaalt wanneer je een kaartje weer ziet.
- **Quiz** met meerkeuzevragen over je flashcards.
- **Quizlet.** Neem flashcards als tekst over van en naar Quizlet.

Een AI kan zich vergissen en is in de ene taal beter dan in de andere. Controleer belangrijke antwoorden in het document zelf.

**Talen.** De app is er in het Nederlands en Engels en volgt je telefoon; kiezen kan ook via Instellingen → Taal. Voor voorlezen in andere talen gebruikt DocuMind een stem op je telefoon die zonder internet werkt, als die er is. Bij Instellingen → Stemmen beluister je de offline stemmen op je telefoon en kies je er een per taal, ook voor Nederlands en Engels.

## Schermafbeeldingen

| Documenten | Zoeken | Voorlezen | Vragen | Samenvatting |
|---|---|---|---|---|
| <img src="screenshots/documenten.png" width="140" alt="Documenten"> | <img src="screenshots/zoeken.png" width="140" alt="Zoeken"> | <img src="screenshots/lezen.png" width="140" alt="Voorlezen"> | <img src="screenshots/vraag.png" width="140" alt="Vragen"> | <img src="screenshots/samenvatting.png" width="140" alt="Samenvatting"> |

## Installeren

**Nodig:** een telefoon met Android 16 of nieuwer en een 64-bits ARM-processor. Voor de AI is 8 GB werkgeheugen aan te raden. DocuMind is getest op een Galaxy S22+ met Android 17 (LineageOS).

### Optie 1: direct op je telefoon (aanbevolen)

1. Tik op je telefoon bovenaan op **Download**. Je kunt ook de [nieuwste versie](https://github.com/notoriouzz/DocuMind/releases/latest) openen en daar **DocuMind-v1.4.0.apk** kiezen.
2. Open het bestand. Vraagt Android of je apps uit deze bron wilt toestaan, sta dat dan eenmalig toe. Waarschuwt Google Play Protect voor een onbekende app, tik dan op **Meer details → Toch installeren**. Dat komt doordat de app niet uit de Play Store komt.
3. Open **DocuMind** en tik op **+** om je eerste document toe te voegen.

### Optie 2: via een computer

Zet USB-foutopsporing aan op je telefoon, sluit hem aan en installeer de gedownloade APK met [adb](https://developer.android.com/tools/adb):

```powershell
adb install -r DocuMind-v1.4.0.apk
```

### Optie 3: zelf bouwen

Je hebt Windows en [Android Studio](https://developer.android.com/studio) nodig. Download deze repository, sluit je telefoon aan en voer dit uit in PowerShell, in de map van het project:

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
powershell -ExecutionPolicy Bypass -File scripts\haal-stem.ps1
.\gradlew.bat installRelease
```

Het eerste script haalt de Nederlandse en Engelse stem op (elk 21 MB). Een zelfgebouwde app heeft een andere handtekening dan de download. Je kunt ze daarom niet over elkaar heen installeren.

### AI toevoegen (optioneel)

Lezen, zoeken en voorlezen werken meteen. De gratis AI voeg je één keer toe, zonder account:

1. Ga in DocuMind naar **Instellingen** en tik op **AI toevoegen**.
2. Tik op **Downloaden**. Je browser haalt het goede bestand op (2,5 GB, gebruik dus wifi).
3. Ga terug naar DocuMind, tik op **Bestand kiezen** en kies de download. De naam kan uit losse letters en cijfers bestaan.
4. Tik op **Download verwijderen** om de ruimte weer vrij te maken.

Doe hetzelfde met **Slimmer zoeken** (165 MB) om ook tekst te vinden die hetzelfde zegt in andere woorden of een andere taal. Houd tijdens het toevoegen ± 6 GB opslagruimte vrij.

Het gaat om [Gemma 4 E2B](https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm) en [EmbeddingGemma 2 Text 270M](https://huggingface.co/litert-community/embeddinggemma-2-text-270m-litert-lm), allebei Apache-2.0. De app linkt naar precies de versies waarmee hij getest is.

### Bijwerken

DocuMind kan zelf niet kijken of er een update is, want de app heeft geen internet. Tik op **Instellingen → Controleren op updates** om de [nieuwste versie](https://github.com/notoriouzz/DocuMind/releases/latest) in je browser te openen en met die van jou te vergelijken. Download hem en installeer hem over de oude heen. Je gegevens blijven staan. Verwijder de oude app niet eerst: dan ben je je documenten in DocuMind kwijt.

## Privacy

- Geen account, geen advertenties, geen tracking. De app heeft geen toestemming voor internet en kan zelf dus niets versturen.
- Delen gebeurt alleen als jij op delen tikt.
- De microfoon gaat alleen aan als jij erop tikt. De opname wordt niet bewaard.
- DocuMind doet niet mee met de back-up van Android. Verwijder je de app of neem je een andere telefoon, dan ben je je documenten, kaartjes en notities in DocuMind kwijt. Bewaar je originele bestanden dus zelf.

## Steun en meehelpen

Vind je de app fijn? Je kunt me op een koffie trakteren via [Ko-fi](https://ko-fi.com/tartaruzz). Werkt er iets niet? Open een issue in deze repository. Wil je meebouwen, lees dan [CONTRIBUTING.nl.md](CONTRIBUTING.nl.md).

## Licentie

© 2026 Tartaruzz. DocuMind is open source onder de [GNU General Public License v3.0](LICENSE). Je mag de app gebruiken, aanpassen en verspreiden. Verspreid je een aangepaste versie, dan moet die ook onder de GPL-3.0 vallen, met de broncode erbij. De gebruikte onderdelen staan in [docs/LICENTIES.md](docs/LICENTIES.md) en in de app onder **Instellingen → Open-source onderdelen**.
