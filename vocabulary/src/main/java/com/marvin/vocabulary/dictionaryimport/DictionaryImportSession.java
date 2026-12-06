package com.marvin.vocabulary.dictionaryimport;

/**
 * One atomic load of the dictionary. Closing the session without a prior {@link #commit} discards everything written so far.
 */
public interface DictionaryImportSession extends AutoCloseable {

    /**
     * Writes one batch of rows.
     *
     * @param batch the rows per table
     */
    void writeBatch(CopyBatch batch);

    /**
     * Stores the header info, analyzes the tables and commits.
     *
     * @param meta the file header
     * @param wordCount number of imported words
     */
    void commit(DictionaryFileMeta meta, long wordCount);

    @Override
    void close();
}
