package com.marvin.vocabulary.dto;

import java.util.List;

/**
 * One part of speech of a looked-up word.
 *
 * @param partOfSpeech the part of speech heading
 * @param definitions  the definitions
 * @param synonyms     the synonyms
 * @param antonyms     the antonyms
 * @param translations the German translations from the local dictionary, empty if none
 */
public record Meaning(
        String partOfSpeech,
        List<Word> definitions,
        List<String> synonyms,
        List<String> antonyms,
        List<MeaningTranslation> translations
) {

    /**
     * Creates a meaning without translations.
     *
     * @param partOfSpeech the part of speech heading
     * @param definitions  the definitions
     * @param synonyms     the synonyms
     * @param antonyms     the antonyms
     */
    public Meaning(final String partOfSpeech, final List<Word> definitions, final List<String> synonyms, final List<String> antonyms) {
        this(partOfSpeech, definitions, synonyms, antonyms, List.of());
    }
}
