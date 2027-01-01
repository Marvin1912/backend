# it-news: gezielte Feeds für Claude, Softwareentwicklung und Arbeitsmarkt

## Ziel
Dauerhaft abgefragte Feeds zu Claude, Softwareentwicklung und zur Lage am Arbeitsmarkt für Entwickler. Das Modul muss
diese Quellen korrekt verarbeiten. Keine LLM-Bewertung, keine Änderung am Frontend.

## Ansätze
- A: nur Feeds per REST anlegen. Verworfen: falsche Daten, fehlende Beschreibungen, zu kurze Aufbewahrung.
- **B (gewählt): Feeds plus drei Korrekturen am Modul.**
- C: zusätzlich LLM-Relevanzbewertung. Verworfen: lohnt sich bei rund 20 Artikeln pro Woche nicht.

## Verhalten
1. **Datum:** `publishedDate`, sonst `updatedDate`, sonst aktuelle Zeit. Gilt für Altersfilter und gespeicherten Wert.
2. **Beschreibung:** Ist `description` nicht vorhanden oder nach dem Entfernen der Tags leer, wird der erste nicht leere
   Eintrag aus `contents` genutzt (gleiche Bereinigung, maximal 4000 Zeichen). Sonst `null`.
3. **Aufbewahrung:** `feed_config.retention_days` (NOT NULL, Default 7, 1 bis 365), auch in `feed_config_aud` (nullable).
   - Beim Abruf werden Artikel übersprungen, die älter als `retention_days` ihres Feeds sind.
   - Die Bereinigung löscht je Artikel nach dem Wert des Feeds mit `name = article.source`. Bei mehreren gleichnamigen
     Feeds zählt der größte Wert, ohne passenden Feed gelten 7 Tage.
   - REST: optionales Feld `retentionDays`. Fehlt es, gilt beim Anlegen 7, beim Ändern bleibt der bisherige Wert.
     Das Frontend kennt das Feld nicht und darf es beim Umschalten nicht zurücksetzen.

## Feeds
Die Feeds werden nach dem Deployment per REST angelegt, nicht per Migration.

| Kategorie | Name | URL | Tage |
|---|---|---|---|
| Claude | Claude Blog | https://claude.com/blog/rss.xml | 7 |
| Claude | Claude Code Changelog | https://code.claude.com/docs/en/changelog/rss.xml | 7 |
| Claude | Simon Willison (Claude) | https://simonwillison.net/tags/claude.atom | 7 |
| Claude | MCP Blog | https://blog.modelcontextprotocol.io/index.xml | 7 |
| Softwareentwicklung | Pragmatic Engineer | https://newsletter.pragmaticengineer.com/feed | 7 |
| Softwareentwicklung | Martin Fowler | https://martinfowler.com/feed.atom | 7 |
| Softwareentwicklung | Addy Osmani | https://addyo.substack.com/feed | 7 |
| Arbeitsmarkt | Indeed Hiring Lab US | https://www.hiringlab.org/feed/ | 30 |
| Arbeitsmarkt | Indeed Hiring Lab DE | https://www.hiringlab.org/de/feed/ | 30 |
| Arbeitsmarkt | IAB-Forum | https://www.iab-forum.de/feed/ | 30 |

Deaktiviert am 2027-01-01: MIT Technology Review (überwiegend fachfremd, häufig ungültiges XML) und Huggingface
(Modelltraining und Robotik statt Softwareentwicklung).
