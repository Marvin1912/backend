package com.marvin.vocabulary.dictionaryimport;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/**
 * One word line of the preprocessed dictionary file. All derived values are taken over unchanged.
 *
 * @param word the spelling
 * @param article {@code a}, {@code an} or null
 * @param suggestable whether the word may appear in search suggestions
 * @param translationCount number of translation entries over all languages
 * @param translationLangCount number of distinct languages in these entries
 * @param senseCount number of meanings
 * @param frequency Zipf frequency, may be null
 * @param entries the part-of-speech entries, never null
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record DictionaryFileWord(
        String word,
        String article,
        boolean suggestable,
        @JsonProperty("translation_count") int translationCount,
        @JsonProperty("translation_lang_count") int translationLangCount,
        @JsonProperty("sense_count") int senseCount,
        Double frequency,
        List<DictionaryFileEntry> entries
) {

    public DictionaryFileWord {
        entries = entries == null ? List.of() : entries;
    }
}
