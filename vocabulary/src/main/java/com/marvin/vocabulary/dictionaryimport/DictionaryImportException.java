package com.marvin.vocabulary.dictionaryimport;

/**
 * Signals a failure while reading or loading the preprocessed dictionary file.
 */
public class DictionaryImportException extends RuntimeException {

    public DictionaryImportException(final String message) {
        super(message);
    }

    public DictionaryImportException(final String message, final Throwable cause) {
        super(message, cause);
    }
}
