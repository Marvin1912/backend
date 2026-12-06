package com.marvin.vocabulary.dictionaryimport;

/**
 * COPY text rows for one batch of words, one string per target table.
 *
 * @param words rows for {@code dictionary.word}
 * @param entries rows for {@code dictionary.word_entry}
 * @param senses rows for {@code dictionary.word_sense}
 * @param translations rows for {@code dictionary.word_translation}
 */
public record CopyBatch(String words, String entries, String senses, String translations) {
}
