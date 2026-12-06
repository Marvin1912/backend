-- kaikki.org-Woerterbuch (Befuellung ausschliesslich durch den Importjob, siehe DictionaryImportService).
-- Eigenes Schema, damit es vom Backup ausgenommen werden kann.
-- Primaerschluessel ohne Sequenz: der Import vergibt die IDs selbst, damit COPY die Fremdschluessel direkt schreiben kann.
-- Indizes werden hier angelegt (nicht erst im Import): ein Re-Import ist nicht vorgesehen, der Mehraufwand beim
-- einmaligen Laden ist daher vernachlaessigbar und das Schema bleibt vollstaendig in den Migrationen beschrieben.
-- Schreibweise: `word` ist je Schreibweise getrennt (March und march sind verschiedene Woerter, wie in kaikki);
-- kein UNIQUE auf word noetig, da jede Schreibweise in der vorverarbeiteten Datei genau einmal vorkommt.

CREATE SCHEMA IF NOT EXISTS dictionary;

CREATE TABLE dictionary.word
(
    id                     bigint PRIMARY KEY,
    word                   text    NOT NULL,
    article                varchar(2),
    suggestable            boolean NOT NULL DEFAULT false,
    translation_count      int     NOT NULL DEFAULT 0,
    translation_lang_count int     NOT NULL DEFAULT 0,
    sense_count            int     NOT NULL DEFAULT 0,
    frequency              numeric
);

COMMENT ON COLUMN dictionary.word.article IS 'Englischer unbestimmter Artikel: a oder an, null wenn unbekannt (nur Nomen)';
COMMENT ON COLUMN dictionary.word.suggestable IS 'Wort darf in den Suchvorschlaegen erscheinen';
COMMENT ON COLUMN dictionary.word.translation_count IS 'Anzahl aller Eintraege in translations[] ueber alle Sprachen und alle Wortarten (Ranking-Ersatzwert)';
COMMENT ON COLUMN dictionary.word.translation_lang_count IS 'Anzahl verschiedener Sprachen in diesen Uebersetzungseintraegen';
COMMENT ON COLUMN dictionary.word.sense_count IS 'Anzahl der Bedeutungen ueber alle Wortarten (ohne reine Flexionsformen)';
COMMENT ON COLUMN dictionary.word.frequency IS 'Zipf-Haeufigkeit aus wordfreq, null wenn nicht berechnet';

CREATE TABLE dictionary.word_entry
(
    id        bigint PRIMARY KEY,
    word_id   bigint NOT NULL REFERENCES dictionary.word (id) ON DELETE CASCADE,
    pos       text,
    ipa       text,
    etymology text
);

CREATE TABLE dictionary.word_sense
(
    id       bigint PRIMARY KEY,
    entry_id bigint NOT NULL REFERENCES dictionary.word_entry (id) ON DELETE CASCADE,
    gloss    text   NOT NULL,
    example  text,
    tags     text[]
);

CREATE TABLE dictionary.word_translation
(
    id          bigint PRIMARY KEY,
    entry_id    bigint NOT NULL REFERENCES dictionary.word_entry (id) ON DELETE CASCADE,
    german_word text   NOT NULL,
    sense_hint  text,
    tags        text[]
);

COMMENT ON TABLE dictionary.word_translation IS 'Nur deutsche Uebersetzungen; tags enthaelt z. B. das Genus';

-- Suche nach Praefix (Autovervollstaendigung) und Fremdschluessel-Spalten
CREATE INDEX idx_dictionary_word_lower ON dictionary.word (lower(word) text_pattern_ops);
CREATE INDEX idx_dictionary_word_entry_word_id ON dictionary.word_entry (word_id);
CREATE INDEX idx_dictionary_word_sense_entry_id ON dictionary.word_sense (entry_id);
CREATE INDEX idx_dictionary_word_translation_entry_id ON dictionary.word_translation (entry_id);

CREATE TABLE dictionary.import_info
(
    id             smallint PRIMARY KEY CHECK (id = 1),
    format_version int         NOT NULL,
    source_sha256  text,
    generated_at   timestamptz,
    imported_at    timestamptz NOT NULL,
    word_count     bigint      NOT NULL
);

-- DeepL-Cache liegt bewusst im Schema vocabulary, damit er mit gesichert wird.
-- pos und context sind NOT NULL (leer = unbekannt), damit der Unique-Key auch ohne Kontext greift.
CREATE TABLE vocabulary.translation_cache
(
    id          bigserial PRIMARY KEY,
    word        text         NOT NULL,
    pos         text         NOT NULL DEFAULT '',
    context     text         NOT NULL DEFAULT '',
    target_lang varchar(10)  NOT NULL,
    text        text         NOT NULL,
    created_at  timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT uq_translation_cache_lookup UNIQUE (word, pos, context, target_lang)
);
