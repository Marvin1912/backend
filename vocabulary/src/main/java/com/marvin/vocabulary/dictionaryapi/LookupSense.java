package com.marvin.vocabulary.dictionaryapi;

/**
 * A single meaning of a dictionary entry as stored in the local dictionary.
 *
 * @param gloss   the definition text
 * @param example an example sentence, may be null
 */
record LookupSense(String gloss, String example) {

}
