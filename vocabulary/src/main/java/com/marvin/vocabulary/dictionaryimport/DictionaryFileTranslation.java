package com.marvin.vocabulary.dictionaryimport;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

/**
 * German translation of an entry.
 *
 * @param word the German word
 * @param sense meaning hint, may be null
 * @param tags tags such as the grammatical gender
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record DictionaryFileTranslation(String word, String sense, List<String> tags) {
}
