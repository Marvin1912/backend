package com.marvin.vocabulary.dto;

import java.util.List;

/**
 * A search suggestion from the local dictionary.
 *
 * @param word the suggested word
 * @param partsOfSpeech the raw kaikki parts of speech of the word, without duplicates
 */
public record WordSuggestion(String word, List<String> partsOfSpeech) {
}
