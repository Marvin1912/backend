package com.marvin.vocabulary.dictionaryapi;

import java.util.List;

/**
 * One part of speech of a word as stored in the local dictionary.
 *
 * @param pos    the kaikki part of speech, e.g. {@code noun} or {@code adj}
 * @param ipa    the preferred IPA transcription, may be null
 * @param senses the meanings in stored order
 */
record LookupEntry(String pos, String ipa, List<LookupSense> senses) {

}
