-- Suchvorschlaege (GET /vocabulary/words/suggestions): Praefixsuche mit Ranking ueber alle Treffer.
-- Bei kurzen Praefixen wie "ho" oder "un" gibt es tausende Treffer, die vor dem Sortieren alle gelesen werden muessen.
-- Der bisherige Index idx_dictionary_word_lower liefert nur die Zeilenadressen, jede Zeile kostet dann einen Heap-Zugriff
-- (Bitmap Heap Scan, kalt mehrere hundert ms). Dieser partielle Index enthaelt alle Spalten des Rankings (INCLUDE), damit die
-- Abfrage als Index Only Scan laeuft. Nur suggestable-Woerter (rund 40 %) sind enthalten, der Index bleibt klein.
-- Beide Zaehlspalten sind enthalten, damit der Wechsel der Ranking-Zaehlung (siehe SuggestionRankingCount) ohne neuen Index moeglich ist.
-- Index Only Scans brauchen eine aktuelle Visibility Map: der Import fuehrt dafuer nach dem Commit VACUUM aus.
CREATE INDEX idx_dictionary_word_suggest ON dictionary.word (lower(word) text_pattern_ops)
    INCLUDE (id, word, frequency, translation_count, translation_lang_count, sense_count)
    WHERE suggestable;
