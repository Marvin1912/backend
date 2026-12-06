package com.marvin.vocabulary.dto;

import java.util.List;

/**
 * Dictionary lookup result for one word.
 *
 * @param word       the spelling of the word
 * @param phonetic   the first available IPA transcription, may be null
 * @param phonetics  all distinct IPA transcriptions
 * @param meanings   one meaning per part of speech
 * @param license    the license of the dictionary data
 * @param sourceUrls links to the sources
 * @param article    the indefinite article ({@code a}/{@code an}) for nouns, null if unknown
 */
public record DictionaryEntry(
        String word,
        String phonetic,
        List<Phonetic> phonetics,
        List<Meaning> meanings,
        License license,
        List<String> sourceUrls,
        String article
) {

    /**
     * Creates an entry without article.
     *
     * @param word       the spelling of the word
     * @param phonetic   the first available IPA transcription
     * @param phonetics  all distinct IPA transcriptions
     * @param meanings   one meaning per part of speech
     * @param license    the license of the dictionary data
     * @param sourceUrls links to the sources
     */
    public DictionaryEntry(
            final String word,
            final String phonetic,
            final List<Phonetic> phonetics,
            final List<Meaning> meanings,
            final License license,
            final List<String> sourceUrls) {
        this(word, phonetic, phonetics, meanings, license, sourceUrls, null);
    }
}
