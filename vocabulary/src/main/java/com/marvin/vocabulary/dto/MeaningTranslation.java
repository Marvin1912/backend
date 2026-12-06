package com.marvin.vocabulary.dto;

import java.util.List;

/**
 * A German translation of a meaning from the local kaikki dictionary.
 *
 * @param word      the German word
 * @param senseHint the English sense the translation belongs to, may be null
 * @param tags      grammatical tags such as the gender, empty if none
 */
public record MeaningTranslation(String word, String senseHint, List<String> tags) {

}
