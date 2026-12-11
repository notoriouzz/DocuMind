# Testdata – bronnen

Alleen openbare bestanden. Wetten en besluiten vallen in Nederland niet onder het auteursrecht (Auteurswet, art. 11).

| Bestand | Bron | Pagina's | Grootte |
|---|---|---|---|
| `DocuMind_testdocument_*.pdf` | Zelf gemaakt (eenvoudige test-PDF's) | 1 / 3 / 12 | < 6 kB |
| `Omgevingsbesluit_stb-2018-290.pdf` | Staatsblad 2018, 290 – https://zoek.officielebekendmakingen.nl/stb-2018-290.pdf | 417 | 1,7 MB |
| `DocuMind_gescand_2_paginas.pdf` | Zelf gemaakt: alleen afbeeldingen van tekst (BW Boek 1, art. 1–2), om OCR te testen | 2 | 140 kB |

Niet in Git (te groot), wel gebruikt bij de eindtest van fase 3:

| Bestand | Bron | Pagina's | Grootte |
|---|---|---|---|
| `Aanvullingsbesluit_stb-2020-400.pdf` | Staatsblad 2020, 400 – https://zoek.officielebekendmakingen.nl/stb-2020-400.pdf | 2087 | 12,8 MB |

Alleen lokaal, **nooit in Git** (auteursrecht; `*.epub` en `testdata/prive/` staan in `.gitignore`): `orwell-nineteen-eighty-four.epub` in de projectmap, door Tartaruzz toegevoegd voor tests met een lang Engelstalig verhaal. DocuMind leest alleen PDF; `testdata/prive/orwell-nineteen-eighty-four.pdf` is de omgezette versie (219 pagina's).

Let op: wetten.overheid.nl biedt geen PDF-download (alleen o.a. RTF); het Staatsblad op officielebekendmakingen.nl wel.
