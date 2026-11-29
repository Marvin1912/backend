package com.marvin.vocabulary.dictionaryapi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;

class LookupTermNormalizerTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "sb. aides|aides",
        "to dodge sb./sth.|dodge",
        "to know sth. by heart|know by heart",
        "sth. looms|looms",
        "to conduct oneself|conduct",
        "to steer clear of sb.|steer clear of",
        "run|run",
        "SB. Aides|Aides",
        "to take sb's place|take place",
        "to take sb.'s place|take place",
        "to take one's time|take time",
        "to help somebody|help",
        "the house|house",
        "an apple|apple",
        "a dog|dog",
        "what a day|what a day",
        "  to   run   |run"
    })
    void normalizeShouldDeriveLookupTerm(final String input, final String expected) {
        assertEquals(expected, LookupTermNormalizer.normalize(input));
    }

    @Test
    void normalizeShouldReturnEmptyWhenOnlyPlaceholders() {
        assertEquals("", LookupTermNormalizer.normalize("sb./sth."));
    }

    @Test
    void containsPlaceholderShouldDetectTokens() {
        assertTrue(LookupTermNormalizer.containsPlaceholder("to dodge sb./sth."));
        assertTrue(LookupTermNormalizer.containsPlaceholder("to conduct oneself"));
        assertTrue(LookupTermNormalizer.containsPlaceholder("Somebody helps"));
        assertFalse(LookupTermNormalizer.containsPlaceholder("run"));
        assertFalse(LookupTermNormalizer.containsPlaceholder(null));
    }
}
