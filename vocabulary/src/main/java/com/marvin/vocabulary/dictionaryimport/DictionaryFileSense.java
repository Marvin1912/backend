package com.marvin.vocabulary.dictionaryimport;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

/**
 * Meaning of an entry.
 *
 * @param gloss the definition
 * @param example short example sentence, may be null
 * @param tags sense tags, may be null
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record DictionaryFileSense(String gloss, String example, List<String> tags) {
}
