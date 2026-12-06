package com.marvin.vocabulary.dictionaryapi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PartOfSpeechMapperTest {

    @ParameterizedTest
    @CsvSource({
        "noun,Noun", "verb,Verb", "adj,Adjective", "adv,Adverb", "prep,Preposition", "name,Proper noun", "phrase,Phrase",
        "prep_phrase,Prepositional phrase", "intj,Interjection", "pron,Pronoun", "conj,Conjunction", "det,Determiner",
        "num,Numeral", "article,Article", "particle,Particle", "prefix,Prefix", "suffix,Suffix", "proverb,Proverb",
        "contraction,Contraction", "symbol,Symbol", "character,Letter"
    })
    void toWiktionaryShouldMapKnownKaikkiValues(final String kaikki, final String expected) {
        assertEquals(expected, PartOfSpeechMapper.toWiktionary(kaikki));
    }

    @Test
    void toWiktionaryShouldCapitalizeUnknownValuesAndReplaceUnderscores() {
        assertEquals("Adv phrase", PartOfSpeechMapper.toWiktionary("adv_phrase"));
        assertEquals("Circumfix", PartOfSpeechMapper.toWiktionary("circumfix"));
    }

    @Test
    void toWiktionaryShouldPassThroughNullAndBlank() {
        assertNull(PartOfSpeechMapper.toWiktionary(null));
        assertEquals("", PartOfSpeechMapper.toWiktionary(""));
    }
}
