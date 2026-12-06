package com.marvin.vocabulary.dictionaryapi;

import java.util.List;

/**
 * A German translation of a dictionary entry as stored in the local dictionary.
 *
 * @param germanWord the German word
 * @param senseHint  the English sense hint, may be null
 * @param tags       grammatical tags such as the gender, empty if none
 */
record LookupTranslation(String germanWord, String senseHint, List<String> tags) {

}
