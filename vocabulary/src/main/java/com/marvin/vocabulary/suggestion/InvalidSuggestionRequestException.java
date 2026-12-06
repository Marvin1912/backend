package com.marvin.vocabulary.suggestion;

/**
 * The suggestion request is invalid (unsupported characters or limit).
 */
public class InvalidSuggestionRequestException extends RuntimeException {

    public InvalidSuggestionRequestException(final String message) {
        super(message);
    }
}
