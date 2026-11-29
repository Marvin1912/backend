package com.marvin.vocabulary.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TranslationTextBuilderTest {

    @ParameterizedTest
    @CsvSource({
        "bat, noun, the bat",
        "bat, NOUN, the bat",
        "bat, ' Noun ', the bat",
        "'  bat  ', noun, the bat",
        "the bat, noun, the bat",
        "The bat, noun, The bat",
        "a bat, noun, a bat",
        "An apple, noun, An apple",
        "another, noun, the another"
    })
    void buildShouldPrefixNounsWithArticle(final String word, final String pos, final String expected) {
        assertEquals(expected, TranslationTextBuilder.build(word, pos));
    }

    @ParameterizedTest
    @CsvSource({
        "file, verb, to file",
        "file, VERB, to file",
        "to file, verb, to file",
        "To file, verb, To file",
        "together, verb, to together"
    })
    void buildShouldPrefixVerbsWithTo(final String word, final String pos, final String expected) {
        assertEquals(expected, TranslationTextBuilder.build(word, pos));
    }

    @Test
    void buildShouldKeepWordForAdjectiveAndOtherPartsOfSpeech() {
        assertEquals("quick", TranslationTextBuilder.build(" quick ", "adjective"));
        assertEquals("quickly", TranslationTextBuilder.build("quickly", "adverb"));
    }

    @Test
    void buildShouldKeepTrimmedWordForNullOrBlankPartOfSpeech() {
        assertEquals("bat", TranslationTextBuilder.build(" bat ", null));
        assertEquals("bat", TranslationTextBuilder.build("bat", ""));
        assertEquals("bat", TranslationTextBuilder.build("bat", "   "));
    }
}
