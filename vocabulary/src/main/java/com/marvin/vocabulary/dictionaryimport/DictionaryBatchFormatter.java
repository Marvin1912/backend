package com.marvin.vocabulary.dictionaryimport;

import static com.marvin.vocabulary.dictionaryimport.DictionaryCopyFormatter.array;
import static com.marvin.vocabulary.dictionaryimport.DictionaryCopyFormatter.row;
import static com.marvin.vocabulary.dictionaryimport.DictionaryCopyFormatter.text;

/**
 * Collects parsed words as COPY rows and assigns the primary keys, so that child rows reference their parents without database round trips.
 */
public class DictionaryBatchFormatter {

    private final StringBuilder words = new StringBuilder();
    private final StringBuilder entries = new StringBuilder();
    private final StringBuilder senses = new StringBuilder();
    private final StringBuilder translations = new StringBuilder();

    private long wordId;
    private long entryId;
    private long senseId;
    private long translationId;
    private int bufferedWords;

    /**
     * Adds a word with all of its entries, senses and translations.
     *
     * @param word the parsed word
     */
    public void add(final DictionaryFileWord word) {
        final long currentWordId = ++wordId;
        words.append(row(String.valueOf(currentWordId), text(word.word()), text(word.article()), String.valueOf(word.suggestable()),
                String.valueOf(word.translationCount()), String.valueOf(word.translationLangCount()), String.valueOf(word.senseCount()),
                word.frequency() == null ? DictionaryCopyFormatter.NULL : String.valueOf(word.frequency())));
        bufferedWords++;
        for (final DictionaryFileEntry entry : word.entries()) {
            addEntry(currentWordId, entry);
        }
    }

    private void addEntry(final long currentWordId, final DictionaryFileEntry entry) {
        final long currentEntryId = ++entryId;
        entries.append(row(String.valueOf(currentEntryId), String.valueOf(currentWordId), text(entry.pos()), text(entry.ipa()),
                text(entry.etymology())));
        for (final DictionaryFileSense sense : entry.senses()) {
            senses.append(row(String.valueOf(++senseId), String.valueOf(currentEntryId), text(sense.gloss()), text(sense.example()),
                    array(sense.tags())));
        }
        for (final DictionaryFileTranslation translation : entry.translationsDe()) {
            translations.append(row(String.valueOf(++translationId), String.valueOf(currentEntryId), text(translation.word()),
                    text(translation.sense()), array(translation.tags())));
        }
    }

    /**
     * Returns the buffered rows and clears the buffers. The id counters keep running.
     *
     * @return the rows per table
     */
    public CopyBatch drain() {
        final CopyBatch batch = new CopyBatch(words.toString(), entries.toString(), senses.toString(), translations.toString());
        words.setLength(0);
        entries.setLength(0);
        senses.setLength(0);
        translations.setLength(0);
        bufferedWords = 0;
        return batch;
    }

    public int bufferedWords() {
        return bufferedWords;
    }

    public long totalWords() {
        return wordId;
    }
}
