# Adapter Application API Documentation

This document provides comprehensive documentation for all APIs in the Adapter Application, based on Spring Reactor and published via Swagger/OpenAPI.

## Overview

The application exposes REST APIs for importing data, managing files, and tracking backup runs. APIs are built with Spring WebFlux for reactive programming.

Swagger UI is available at: `http://localhost:9001/swagger-ui.html` (assuming default port 9001)

OpenAPI spec: `http://localhost:9001/v3/api-docs`

## Controllers and Endpoints

### 1. AdapterController

Handles import triggers for cost data.

#### POST /import/costs
Triggers cost data import.

**Request:**
- Method: POST
- Content-Type: N/A
- Body: None

**Response:**
- Status: 200 OK
- Body: None (Void)

**Description:** Initiates the import process for cost data from configured sources.

### 2. CamtController

Handles CAMT (Cash Management) file processing for banking transactions.

#### POST /camt-entries
Parses and extracts booking entries from uploaded CAMT zip files.

**Request:**
- Method: POST
- Content-Type: multipart/form-data
- Body: Multipart file with key "file" (zip file containing CAMT XML files)

**Response:**
- Status: 200 OK
- Content-Type: application/json
- Body: `BookingsDTO`

**BookingsDTO Schema:**
```json
{
  "bookingsPerMonth": [
    {
      "year": 2023,
      "month": 12,
      "usualBookings": [...],
      "dailyCosts": [...],
      "incomes": [...]
    }
  ]
}
```

**BookingEntryDTO Schema:**
```json
{
  "creditDebitCode": "CRDT|DBIT",
  "entryInfo": "string",
  "amount": "BigDecimal",
  "bookingDate": "LocalDate",
  "firstOfMonth": "LocalDate",
  "debitName": "string",
  "debitIban": "string",
  "creditName": "string",
  "creditIban": "string",
  "additionalInfo": "string"
}
```

**Description:** Uploads a zip file containing CAMT.052.001.08 XML files, parses them, and returns categorized booking entries grouped by month.

### 3. BackupRunController

Manages and retrieves information about backup upload runs.

#### GET /backups
Retrieves a paginated list of backup runs with optional filtering.

**Request:**
- Method: GET
- Query Parameters:
  - `from` (LocalDateTime, ISO format): Start date filter
  - `to` (LocalDateTime, ISO format): End date filter
  - `status` (String): Status filter (SUCCESS, FAILED, IN_PROGRESS)
  - `limit` (int, default 20): Page size
  - `offset` (int, default 0): Page offset

**Response:**
- Status: 200 OK
- Content-Type: application/json
- Body: Page<BackupRunDTO>

**BackupRunDTO Schema:**
```json
{
  "id": "long",
  "fileName": "string",
  "status": "string",
  "startedAt": "LocalDateTime",
  "finishedAt": "LocalDateTime",
  "durationMs": "long",
  "uploadSuccess": "boolean",
  "errorMessage": "string"
}
```

#### GET /backups/{id}
Retrieves details of a specific backup run.

**Request:**
- Method: GET
- Path Parameter: `id` (Long) - Backup run ID

**Response:**
- Status: 200 OK / 404 Not Found
- Content-Type: application/json
- Body: BackupRunDTO

### 4. FileListController

Manages file operations in Google Drive.

#### GET /files/list
Lists all files and folders in the configured Google Drive parent folder.

**Request:**
- Method: GET
- Content-Type: N/A

**Response:**
- Status: 200 OK / 500 Internal Server Error
- Content-Type: application/json
- Body: FileListResponse

**FileListResponse Schema:**
```json
{
  "success": true,
  "message": "string",
  "files": [
    {
      "id": "string",
      "name": "string",
      "size": "long",
      "modifiedTime": "Instant",
      "webViewLink": "string"
    }
  ],
  "timestamp": "Instant"
}
```

#### DELETE /files/{fileId}
Deletes a specific file from Google Drive.

**Request:**
- Method: DELETE
- Path Parameter: `fileId` (String) - Google Drive file ID

**Response:**
- Status: 200 OK / 400 Bad Request / 404 Not Found / 500 Internal Server Error
- Content-Type: application/json
- Body: FileDeleteResponse

**FileDeleteResponse Schema:**
```json
{
  "success": true,
  "message": "string",
  "fileId": "string",
  "timestamp": "Instant"
}
```

## Error Handling

- 400 Bad Request: Invalid parameters or malformed requests
- 404 Not Found: Resource not found
- 500 Internal Server Error: Server-side errors

Response bodies for errors typically include error messages in the respective DTOs.

## Authentication and Security

The application uses Spring Security configuration (see SecurityConfig.java). Specific authentication mechanisms depend on the deployment environment.

## Configuration

APIs are configured via application.yaml with environment variables for database connections, file paths, and external service credentials.

### 5. ClimateController

Exposes current climate sensor readings sourced from InfluxDB.

#### GET /climate/readings
Returns the most recent temperature reading for each configured climate sensor, optionally enriched with the matching humidity reading.

**Request:**
- Method: GET
- Content-Type: N/A
- Body: None

**Response:**
- Status: 200 OK
- Content-Type: application/json
- Body: `TemperatureReading[]`

**TemperatureReading Schema:**
```json
[
  {
    "sensorId": "draussen_temperature",
    "label": "Draußen",
    "location": "outdoor",
    "temperatureC": 21.5,
    "humidityPct": 55.0,
    "measuredAt": "2026-05-16T10:00:00Z"
  }
]
```

`humidityPct` is optional and is omitted from the JSON payload when the humidity sensor has no recent record.

**Sample curl:**
```bash
curl -s http://localhost:9001/climate/readings | jq .
```

**Description:** Queries the `sensor_data` InfluxDB bucket for the latest `°C` measurement matching the configured temperature `entity_id` (default `draussen_temperature`) and the latest `%` measurement matching the humidity `entity_id` (default `draussen_humidity`). Temperature and humidity are queried in parallel and merged into a single reading; a missing humidity record does not block the response. Returns an empty JSON array when no temperature data is available. The entity IDs are configurable via the `CLIMATE_OUTDOOR_ENTITY_ID` and `CLIMATE_OUTDOOR_HUMIDITY_ENTITY_ID` environment variables.

### 6. DictionaryImportController

Loads the preprocessed kaikki.org dictionary file (`dictionary-en-v1.jsonl.gz`, produced by `vocabulary/tools/kaikki-preprocess`) into the schema `dictionary`. The file path is configured via `vocabulary.dictionary.import.file` (environment variable `VOCABULARY_DICTIONARY_IMPORT_FILE`, default `/data/kaikki/dictionary-en-v1.jsonl.gz`).

#### POST /vocabulary/dictionary/import

Starts the import asynchronously (on `Schedulers.boundedElastic()`).

**Query parameters:**
- `force` (optional, default `false`): empties the dictionary tables (`TRUNCATE ... CASCADE`) inside the import transaction before loading. If the import fails, the old data stays untouched.

**Responses:**
- `202 Accepted`: import started; body is the current status.
- `409 Conflict`: an import is already running, or the dictionary already contains data and `force` is not set.

**Sample curl:**
```bash
curl -s -X POST "http://localhost:9001/vocabulary/dictionary/import?force=true" | jq .
```

**Description:** The whole load runs in a single transaction. The file is streamed line by line (`format_version` must be `1`, the header `word_count` must match the number of words, defective lines are skipped and counted, more than 0.1 % defective lines aborts the import). Rows are written with PostgreSQL `COPY` in batches; afterwards `dictionary.import_info` is filled and all tables are analyzed. The indexes are part of the Flyway migrations `V1_6` and `V1_7`. After the commit (outside of the transaction) `VACUUM dictionary.word` runs so that the suggestion query can use index-only scans; a failing vacuum is only logged. On any error nothing is kept.

#### GET /vocabulary/dictionary/import

Returns the status of the last import.

**Response (200):**
```json
{
  "state": "DONE",
  "startedAt": "2026-12-06T10:32:35Z",
  "finishedAt": "2026-12-06T10:33:17Z",
  "wordsImported": 1395301,
  "skippedLines": 0,
  "error": null,
  "formatVersion": 1,
  "sourceSha256": "51fed1be...",
  "generatedAt": "2026-12-06T10:17:07Z",
  "headerWordCount": 1395301
}
```

`state` is one of `IDLE` (nothing started since the application start), `RUNNING`, `DONE`, `FAILED` (see `error`).

### 7. FlashcardController: dictionary lookup

Looks up English words in the local kaikki.org dictionary (schema `dictionary`, filled by the import above). There are no requests to wiktionary.org anymore.

#### GET /vocabulary/words?word={word}
#### GET /vocabulary/words/{word}

**Response:** `200 OK` with a JSON array of dictionary entries, one entry per matching spelling (exact spelling first, then other capitalizations, e.g. `March` and `march`).

```json
[
  {
    "word": "house",
    "phonetic": "/haʊ̯s/",
    "phonetics": [{"text": "/haʊ̯s/", "audio": null, "sourceUrl": null, "license": null}],
    "meanings": [
      {
        "partOfSpeech": "Noun",
        "definitions": [{"definition": "A structure built or serving as an abode of human beings.", "example": "This is my house and my family's ancestral home.", "synonyms": [], "antonyms": []}],
        "synonyms": [],
        "antonyms": [],
        "translations": [
          {"word": "Haus", "senseHint": "human abode", "tags": ["neuter"]}
        ]
      }
    ],
    "license": {"name": "CC BY-SA 4.0", "url": "https://creativecommons.org/licenses/by-sa/4.0/"},
    "sourceUrls": ["https://en.wiktionary.org/wiki/house"],
    "article": "a"
  }
]
```

- `meanings`: one per part of speech (`word_entry`), `partOfSpeech` with Wiktionary headings (`Noun`, `Verb`, `Adjective`, `Adverb`, `Preposition`, `Proper noun`, `Phrase`, `Prepositional phrase`, `Interjection`, `Pronoun`, `Conjunction`, `Determiner`, `Numeral`, `Article`, `Particle`, `Prefix`, `Suffix`, `Proverb`, `Contraction`, `Symbol`, `Letter`); unknown kaikki values get an upper-case first letter and `_` replaced by a space. Inflected forms are included (`houses` returns "plural of house").
- `translations` (per meaning): German translations from `dictionary.word_translation` of the matching entry (`german_word` as `word`, `sense_hint` as `senseHint`, `tags`, e.g. the gender), in ID order, i.e. the order of kaikki. The field is always present; it is an empty array if the dictionary has no German translation for the entry (e.g. `stupendous`). Group by `senseHint` to pick the fitting translation. If no meaning has translations, the client falls back to the DeepL endpoint `GET /vocabulary/flashcards/translations`, which is unchanged. The translations are loaded with one additional query (`entry_id = ANY(?)`) for all entries of the lookup, there is no cache (the table `vocabulary.translation_cache` is dropped by migration `V1_8`).
- `phonetic`: IPA of the first entry that has one; `phonetics`: all distinct IPA values.
- `article`: `a`, `an` or `null` (only nouns).
- The lookup term is normalized as before (placeholders such as `sb.`/`sth.` and a leading `to`/`a`/`an`/`the` are removed). A multi-word term without a match falls back to its first token.

**Errors:** `400` for invalid input (only letters, spaces and hyphens), `404` (`WORD_NOT_FOUND`) if nothing is found, `500` (`DICTIONARY_DB_ERROR`) on database errors.

**Sample curl:**
```bash
curl -s "http://localhost:9001/vocabulary/words?word=house" | jq .
```

### 8. WordSuggestionController

Search suggestions from the local dictionary (schema `dictionary`, see `DictionaryImportController`) while typing an English word. The blocking JDBC query runs on `Schedulers.boundedElastic()`.

#### GET /vocabulary/words/suggestions

**Query parameters:**
- `prefix` (required): the typed text. It is trimmed; matching is case-insensitive. Fewer than 2 characters (after trimming) return an empty array. Only letters, spaces, hyphens and apostrophes are allowed, otherwise `400`. `LIKE` wildcards are escaped.
- `limit` (optional, default `10`): maximum number of results. Values above `25` are capped at `25`; values below `1` or non-numeric values return `400`.

**Sample curl:**
```bash
curl -s "http://localhost:9001/vocabulary/words/suggestions?prefix=ho&limit=10" | jq .
```

**Response (200):**
```json
[
  {"word": "house", "partsOfSpeech": ["noun", "verb"]},
  {"word": "home", "partsOfSpeech": ["noun", "verb", "adj", "adv"]}
]
```

`partsOfSpeech` are the raw kaikki parts of speech of the word (`dictionary.word_entry.pos`) without duplicates, in the order of the entries.

**Responses:**
- `200 OK`: ranked suggestions (possibly empty).
- `400 Bad Request`: unsupported characters in `prefix`, or invalid `limit`.

**Description:** Only words with `suggestable = true` whose lower-cased spelling starts with the prefix are returned. Ranking: an identical spelling (`word = prefix`, case-sensitive, so `ST` does not outrank `stone` for `st`) first, then `frequency` (descending, null last), then the translation count (`translation_count`; the choice is encapsulated in `SuggestionRankingCount.ACTIVE`, spike #298), `sense_count` (descending), word length and the word itself. The query is served by the partial covering index `idx_dictionary_word_suggest` (migration `V1_7`) as an index-only scan.

## Reactive Programming

All APIs are built with Spring WebFlux and Reactor, supporting non-blocking, asynchronous operations suitable for high-throughput scenarios.