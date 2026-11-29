package com.marvin.vocabulary.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TranslationTextBuilderPlaceholderTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "sb. aids|verb|somebody aids",
        "sth. looms|verb|something looms",
        "sth. looms|noun|something looms",
        "to dodge sb./sth.|verb|to dodge somebody/something",
        "dodge sb.|verb|to dodge somebody",
        "to know sth. by heart|verb|to know something by heart",
        "to take sb's place|verb|to take somebody's place",
        "to take sb.'s place|verb|to take somebody's place",
        "to take sth's place|verb|to take something's place",
        "SB. aids|verb|somebody aids",
        "someone helps|verb|someone helps",
        "sb. aids||somebody aids",
        "to conduct oneself|verb|to conduct oneself"
    })
    void buildShouldExpandPlaceholders(final String word, final String pos, final String expected) {
        assertEquals(expected, TranslationTextBuilder.build(word, pos));
    }
}
