package com.marvin.vocabulary.dictionaryimport;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/**
 * Part-of-speech entry of a word.
 *
 * @param pos part of speech as in kaikki
 * @param ipa preferred IPA, may be null
 * @param etymology etymology, may be null
 * @param senses the meanings, never null
 * @param translationsDe the German translations, never null
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record DictionaryFileEntry(
        String pos,
        String ipa,
        String etymology,
        List<DictionaryFileSense> senses,
        @JsonProperty("translations_de") List<DictionaryFileTranslation> translationsDe
) {

    public DictionaryFileEntry {
        senses = senses == null ? List.of() : senses;
        translationsDe = translationsDe == null ? List.of() : translationsDe;
    }
}
