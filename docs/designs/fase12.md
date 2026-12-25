# Fase 12: updates, telefoonstemmen, balk en grote documenten

25-12-2026 · Status: ontwerp, gebouwd op branch `fase12`, getest op de S22+ (uitslag in `PROJECT_STATUS.md`).

DocuMind is een Android-app (Android 16+, Kotlin, Jetpack Compose) die documenten leest, doorzoekt, voorleest en er vragen over beantwoordt met een AI op de telefoon. De app heeft **geen internettoestemming**; dat blijft zo. Verspreiding gaat via GitHub Releases, niet via de Play Store.

## Doel
Zes wensen van de maker (Tartaruzz), plus de fouten die tijdens het onderzoek gevonden zijn.

## 1. Versienummer in de bestandsnaam
**Nu:** elke release heeft een bestand `DocuMind.apk`. De Download-knop in `README.md` en `README.nl.md` wijst naar `releases/latest/download/DocuMind.apk`; GitHub stuurt dat door naar het bestand met die naam in de nieuwste release. Uitbrengen gebeurt met de hand.

**Straks:** het bestand heet `DocuMind-v<versie>.apk`. Eén script, `scripts/uitbrengen.ps1`, doet in deze volgorde:
1. nakijken of `main` schoon is en gelijk aan GitHub, dan bouwen met unit tests en lint;
2. de versie lezen uit het gebouwde bestand (`output-metadata.json`) en controleren: getekend met de eigen sleutel (niet met de debugsleutel die Gradle pakt als de sleutel ontbreekt), geen internet, versie nog niet uitgebracht;
3. na een J/N-vraag een **concept**-release maken, het bestand terug downloaden, vergelijken (SHA-256) en dan pas openbaar maken; de tag ontstaat op dat moment;
4. als laatste de Download-knop en de installatie-uitleg in beide README's bijwerken, vastleggen en versturen.

Mislukt er iets vóór het openbaar maken, dan merkt niemand er iets van en kan het script opnieuw. De knop wijst altijd naar een bestand dat bestaat; in de minuut tussen stap 3 en 4 krijg je hooguit de vorige versie. Met `-Proef` stopt het na de controles en gaat er niets naar GitHub.

**Gevolg:** de Download-knop wijst naar het bestand van één versie en het script houdt hem bij. Bestaande releases blijven zoals ze zijn. Wie de oude vaste link `latest/download/DocuMind.apk` bewaarde, krijgt na de volgende release "niet gevonden". Een tweede kopie zonder nummer zou dat oplossen, maar gaat tegen de wens in dat elk bestand een nummer heeft.

## 2. Controleren op updates
Een rij in Instellingen → Over, direct boven "Gemaakt door": **Controleren op updates**, met eronder "Je hebt versie X. Bekijk de nieuwste versie op GitHub." Tikken opent `https://github.com/notoriouzz/DocuMind/releases/latest` in de browser. De app zelf kan niet vergelijken, want dat vraagt internet.

## 3. Stemmen van de telefoon
**Nu:** Nederlands en Engels gebruiken de ingebouwde stem (`IngebouwdeStem`). Andere talen gebruiken automatisch een stem van de telefoon (`SysteemStem`, Android TextToSpeech), maar alleen een die zonder internet werkt.

**Straks:** Instellingen → Voorlezen → **Stemmen**. Per taal kies je één stem. Nederlands en Engels staan er altijd; Duits, Frans, Spaans, Italiaans, Portugees, Turks en Pools alleen als er een stem voor is (dat zijn de talen die de app in een tekst herkent):
- "DocuMind" (ingebouwd; alleen Nederlands en Engels) of "Automatisch" (andere talen) is de standaard;
- daaronder de stemmen van alle voorleesprogramma's op de telefoon die geïnstalleerd zijn en zonder internet werken, met de naam van het programma en de kwaliteit;
- elke stem heeft een knop om een voorbeeldzin te horen.

Stemmen die internet nodig hebben, toont de app niet: die sturen de tekst van je document naar een server. Een voorleesprogramma is wel een andere app die de tekst krijgt; dat staat in de uitleg op het scherm. Een knop opent de Android-instellingen voor voorleesprogramma's, om stemmen toe te voegen.

De keuze staat in de bestaande instellingen (DataStore), per taal als programma + stemnaam. Volgorde bij het voorlezen: gekozen stem → ingebouwde stem → stem die Android kiest → melding. Elke stap wordt één keer geprobeerd, dus nooit een eindeloze lus. Is de gekozen stem weg, dan staat dat ook op het scherm Stemmen; de keuze blijft bewaard. Bij het beluisteren van een voorbeeld valt de app nooit terug op een andere stem. Wijzigen geldt vanaf de volgende keer dat je op afspelen tikt.

Android pakt stilletjes een ander voorleesprogramma als het gevraagde weg is. Daarom kijkt de app eerst zelf of het er nog is.

## 4. Tegel "Verder lezen" weghalen
Lang drukken op de tegel bovenaan Documenten opent een menu met **Niet meer tonen**. De tegel is dan weg tot je weer een document opent. Document en leespositie blijven. Bewaard als één tijdstip in de instellingen: de tegel toont alleen een document dat daarna geopend is. Voorlezen bewaart alleen nog de plek en telt niet meer als openen, anders kwam de tegel bij de volgende pagina terug.

## 5. Plusknop in de balk
De plus wordt een gewoon vak in de rij van de balk: even hoog en even rond als de vier andere knoppen, wel in de hoofdkleur. Niets steekt meer uit; de balk blijft 64 dp hoog.

## 6. Grote documenten
Na het lezen berekent het optionele zoekmodel per tekststuk (± 400 woorden) een vector, op de GPU. Een boek van 814 pagina's geeft ± 1000 stukken; bij 0,55–0,7 s per stuk is dat 9 tot 12 minuten (gemeten snelheid op een Galaxy S22+, aantal berekend).

**Fout:** `TekstLeesWorker` leest eerst alle documenten en berekent dan alle vectoren. Voeg je tijdens die minuten een brief toe, dan staat die in de wachtrij tot alles klaar is; tot dan kun je hem niet doorzoeken, voorlezen of laten samenvatten.
**Oplossing:** tussen twee porties kijkt de verwerker of er een nieuw document wacht. Zo ja: eerst dat document lezen, daarna verder met de vectoren. Het kortste document gaat voor. Ook een lange scan (tekstherkenning) stapt na elke pagina opzij voor een korter document. Een portie is 4 stukken in plaats van 16, want een zoekopdracht wacht tot de portie klaar is (was ± 10 s, nu ± 2–3 s, berekend).

## 7. Zoeken in alle documenten
**Fout 1:** de lijst stond op titel en stopte na 300 pagina's. Bij een veelvoorkomend woord verdwenen documenten achteraan in het alfabet, zonder dat je wist welke. **Nu:** elk document waar je woorden in staan komt in de lijst, met de eerste 5 pagina's en het totaal; de rest bekijk je in het document.
**Fout 2:** de app zei niet dat een document nog niet gelezen was. **Nu:** er staat een regel bij als er nog documenten (of betekenis-vectoren) ontbreken.
**Fout 3:** in de weergave "Alleen tekst" waren de treffers niet geel. **Nu wel.**
Het geheugen bij zoeken op betekenis groeit niet meer mee met het aantal boeken: de vectoren worden in porties gelezen.


Het vreemde geluid dat de maker hoorde bij zo'n boek is **niet verklaard**. De code voor het toevoegen maakt geen geluid en de meldingen zijn stil. Eerst meten op de telefoon (plan in `PROJECT_STATUS.md`), dan pas iets veranderen.

## Bestanden
| Bestand | Wat |
|---|---|
| `scripts/uitbrengen.ps1` | Create |
| `ui/instellingen/StemmenScherm.kt` | Create |
| `ui/instellingen/InstellingenScherm.kt`, `HandleidingScherm.kt` (teksten), `navigation/` | Modify |
| `ui/viewer/SysteemStem.kt`, `Voorlezer.kt`, `AppContainer.kt` | Modify |
| `data/InstellingenRepository.kt` | Modify (stem per taal, tegel verborgen) |
| `ui/PilBalk.kt`, `ui/Regel.kt`, `ui/documenten/DocumentenScherm.kt`, `DocumentenViewModel.kt` | Modify |
| `work/TekstLeesWorker.kt`, `data/DocumentVerwerker.kt` | Modify |
| `data/Zoeken.kt`, `data/db/Daos.kt`, `data/DocumentRepository.kt`, `rag/Ophalen.kt`, `ui/zoeken/` | Modify |
| `ui/viewer/LeesmodusUi.kt`, `ViewerScherm.kt` | Modify |
| `README.md`, `README.nl.md`, `CONTRIBUTING.md`, `CONTRIBUTING.nl.md` | Modify |
| `FilterTest`, `SysteemStemTest`, `ZoekTest`, `DocumentRepositoryTest` | Test |
| `res/values/strings.xml`, `res/values-nl/strings.xml` | Modify |

## Buiten dit ontwerp
Automatisch op updates controleren, stemmen downloaden in de app, internetstemmen, een eigen toonhoogte per stem.

## Klaar als
Unit tests en lint zijn schoon, `uitbrengen.ps1 -Proef` slaagt, en op de telefoon is nagekeken: elke nieuwe knop in licht, donker, Engels en Nederlands; een telefoonstem horen en kiezen, en hem daarna in Android verwijderen (dan leest de standaardstem); een brief toevoegen tijdens het berekenen van een groot boek.
