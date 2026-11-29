package com.marvin.vocabulary.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class GermanPlaceholderAbbreviatorTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "Jemand hilft|jd. hilft",
        "jemandem/etwas ausweichen|jdm./etw. ausweichen",
        "sich in jemanden/etwas verlieben|sich in jdn./etw. verlieben",
        "etwas auswendig wissen|etw. auswendig wissen",
        "etwas ragt bedrohlich empor|etw. ragt bedrohlich empor",
        "jemandes Haus|jds. Haus",
        "ausweichen etwas.|ausweichen etw.",
        "etwasartig|etwasartig",
        "laufen|laufen"
    })
    void abbreviateShouldUseCardStyle(final String input, final String expected) {
        assertEquals(expected, GermanPlaceholderAbbreviator.abbreviate(input));
    }

    @org.junit.jupiter.api.Test
    void abbreviateShouldReturnNullForNull() {
        assertEquals(null, GermanPlaceholderAbbreviator.abbreviate(null));
    }
}
