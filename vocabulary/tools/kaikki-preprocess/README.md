# kaikki-preprocess

Bereitet den englischen Wiktionary-Export von [kaikki.org](https://kaikki.org/dictionary/English/) für die Vokabel-App auf.
Aus der mehrere GB großen JSONL-Datei wird eine kleine, gzip-komprimierte Datei mit genau den Daten, die das Backend braucht.
Die Datei wird vom Java-Import (backend#292) in das Schema `dictionary` geladen.

Issues: backend#299 (Skript), backend#293 (Artikel). Konzept: https://claude.ai/artifact/HcXrwxYVg6xW9fY7MHPMm9

## Voraussetzungen

- Python ≥ 3.11, nur Standardbibliothek
- Optional `wordfreq` (`pip install wordfreq`) für `--with-frequency`

## Aufruf

```bash
python3 preprocess.py --input kaikki.org-dictionary-English-words.jsonl \
                      --output dictionary-en-v1.jsonl.gz \
                      [--with-etymology] [--with-frequency]
```

Die Eingabe darf auch `.jsonl.gz` sein. Danach die Ausgabe auf das PV des `applications`-Pods kopieren
(gemountet unter `/data`, z. B. `/data/kaikki/dictionary-en-v1.jsonl.gz`) und den Import starten.

## Tests

```bash
python3 -m unittest discover -s tests
```

`tests/fixtures/expected-output.jsonl` ist die erwartete Ausgabe für `tests/fixtures/sample-input.jsonl`
(hier unkomprimiert). Sie ist der **Vertrag mit dem Java-Import** und dient dort ebenfalls als Testfixture.
Bei Formatänderungen `FORMAT_VERSION` erhöhen und beide Seiten anpassen.

## Ausgabeformat (`format_version` 1)

JSONL, gzip. Die erste Zeile ist ein Header, danach folgt eine Zeile pro Wort (alle Wortarten zusammengeführt).
Header und Daten sind zwei aneinandergehängte gzip-Member; das ergibt einen gültigen gzip-Stream
(`GZIPInputStream` und `gzip` lesen ihn in einem Rutsch).

```json
{"_meta": {"format_version": 1, "source_file": "…jsonl", "source_sha256": "…", "generated_at": "2026-12-06T10:12:00Z",
           "word_count": 1395301, "options": {"etymology": false, "frequency": false}, "stats": {…}}}
{"word": "house", "article": "a", "suggestable": true, "translation_count": 6, "translation_lang_count": 4,
 "sense_count": 4, "frequency": null,
 "entries": [{"pos": "noun", "ipa": "/haʊ̯s/", "etymology": null,
              "senses": [{"gloss": "…", "example": "…", "tags": ["countable"]}],
              "translations_de": [{"word": "Haus", "sense": "human abode", "tags": ["neuter"]}]}]}
```

| Feld | Bedeutung |
| --- | --- |
| `word` | Schreibweise wie in kaikki; „March“ und „march“ sind getrennte Wörter |
| `article` | `a` / `an` / `null`, nur für Nomen (siehe unten) |
| `suggestable` | Wort darf in den Suchvorschlägen erscheinen |
| `translation_count` | Alle Übersetzungseinträge über **alle Sprachen** und Wortarten (Ranking-Ersatzwert) |
| `translation_lang_count` | Anzahl verschiedener Sprachen in diesen Einträgen |
| `sense_count` | Bedeutungen ohne reine Flexionsformen (`form-of`) |
| `frequency` | Zipf-Wert aus wordfreq, nur mit `--with-frequency`, sonst `null` |
| `entries[].pos` | Wortart wie in kaikki (`noun`, `verb`, `adj`, `adv`, `name`, `phrase` …), Mapping erst im Backend |
| `entries[].ipa` | Bevorzugte IPA-Variante oder `null` |
| `entries[].etymology` | Herkunft, nur mit `--with-etymology`, sonst `null` |
| `entries[].senses[]` | `gloss`, `example` (oder `null`), `tags` |
| `entries[].translations_de[]` | Deutsche Übersetzungen: `word`, `sense` (Bedeutungshinweis), `tags` (z. B. Genus) |

## Regeln

- **Gruppierung:** Alle Zeilen eines Wortes stehen in kaikki direkt hintereinander. Das Skript streamt daher mit wenig
  Speicher. Stehen sie doch einmal nicht zusammen, bricht es mit `NonAdjacentWordError` ab.
- **Wortarten:** Gleiche Wortart mehrfach (z. B. `noun` aus zwei Etymologien) → ein Entry. IPA vom ersten Vorkommen.
- **Bedeutungen:** Bei Unterbedeutungen die spezifischste (letzte) Glosse. Bedeutungen ohne Glosse entfallen,
  Wörter ganz ohne Glosse ebenfalls.
- **Beispiele:** Nur kurze Beispielsätze (`type = "example"`). Literaturzitate (`quotation`) werden ignoriert.
- **Flexionsformen** (`form-of`, z. B. „houses“ → „plural of house“) bleiben für den Lookup erhalten,
  zählen aber nicht in `sense_count` und sind nicht `suggestable`.
- **Übersetzungen:** aus `senses[].translations` und dem älteren `translations` auf oberster Ebene; Sprachcode aus
  `lang_code` oder `code`. Gezählt werden alle Sprachen, ausgegeben nur `de` mit Wort (Duplikate pro Entry entfernt).
- **`suggestable`:** mindestens ein Entry `noun`/`verb`/`adj`/`adv` mit einer Bedeutung ohne die Tags
  `form-of`, `alt-of`, `misspelling`, `obsolete`, `archaic`, `rare`, `abbreviation`, `initialism`, `acronym`.
  Wendungen, Namen usw. bleiben im Lookup, erscheinen aber nicht in den Vorschlägen.
- **IPA-Wahl:** Received Pronunciation → UK/British → General American → US → ohne Tag → sonstige;
  bei Gleichstand phonemisch (`/…/`) vor phonetisch (`[…]`); Fragmente wie `[-ɾi]` werden ignoriert.
- **Artikel** (nur für Nomen mit mindestens einer regulären Bedeutung), in dieser Reihenfolge:
  1. IPA des Nomens, sonst IPA einer anderen Wortart desselben Wortes
  2. Vokal als erster Laut → `an`, Konsonant (inkl. `j`, `w`) → `a`; optionaler Laut wie `(h)` → unentscheidbar
  3. Mehrwort-Nomen ohne IPA („railway station“) → Artikel des ersten Wortes aus einem ersten Durchlauf über die Datei
  4. sonst `null`: das Frontend fragt wie bisher per Dialog. Eine Buchstabenregel gibt es bewusst nicht.

## Messwerte (kaikki-Export vom Dezember 2026)

Eingabe `kaikki.org-dictionary-English-words.jsonl`: 3.431 MB, 1.499.161 Zeilen, alle `lang_code = "en"`.

| Kennzahl | Wert |
| --- | --- |
| Wörter in der Ausgabe | 1.395.301 (810 ohne Glosse verworfen) |
| davon `suggestable` | 572.195 |
| mit Artikel | 183.643 |
| mit deutscher Übersetzung | 67.648 |
| Ausgabegröße | 55,5 MB gzip (568 MB unkomprimiert) |
| Laufzeit | 121 s (2 Durchläufe) |
| Arbeitsspeicher (max. RSS) | 204 MB |

Beobachtungen aus der Analyse:

- Übersetzungen stehen fast nur an den Bedeutungen (3,25 Mio.), oben nur 0,35 Mio.; beide Felder `lang_code` und `code` sind gesetzt.
- IPA haben nur rund 9 % der Zeilen; für häufige Wörter ist sie aber fast immer vorhanden.
- Unter den 10.000 Wörtern mit den meisten Übersetzungen haben 8.780 von 8.898 Nomen einen Artikel und 9.975 eine deutsche Übersetzung.
- Ranking-Stichprobe: Präfix „ho“ → house, horse, home, hot, how …; „kn“ → know, knot, knife, knee …
  (Vergleich `translation_count` vs. `translation_lang_count`: backend#298).
