package com.marvin.vocabulary.suggestion;

/**
 * Column of {@code dictionary.word} that serves as ranking substitute for the word frequency. Whether all translation entries or the number of distinct
 * languages ranks better is open (spike #298). Switching is a one-line change of {@link #ACTIVE}; the index {@code idx_dictionary_word_suggest} covers both.
 */
public enum SuggestionRankingCount {

    TRANSLATION_COUNT("translation_count"),
    TRANSLATION_LANG_COUNT("translation_lang_count");

    /** The count used for ranking. */
    public static final SuggestionRankingCount ACTIVE = TRANSLATION_COUNT;

    private final String column;

    SuggestionRankingCount(final String column) {
        this.column = column;
    }

    /**
     * Returns the column name.
     *
     * @return the SQL column name
     */
    public String column() {
        return column;
    }
}
