package com.marvin.vocabulary.dictionaryimport;

/**
 * Database access of the dictionary import.
 */
public interface DictionaryImportStore {

    /**
     * Tells whether the dictionary already contains words.
     *
     * @return true if data is present
     */
    boolean hasData();

    /**
     * Starts a load session in its own transaction.
     *
     * @param truncateFirst whether to empty the dictionary tables inside the same transaction first
     * @return the session
     */
    DictionaryImportSession begin(boolean truncateFirst);

    /**
     * Updates the visibility map of {@code dictionary.word} so that the suggestion query can use index-only scans. Must run outside of a transaction, i.e.
     * after the import session has been committed and closed.
     */
    void vacuum();
}
