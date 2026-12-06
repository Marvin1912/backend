package com.marvin.vocabulary.dictionaryapi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.marvin.vocabulary.dto.DictionaryEntry;
import com.marvin.vocabulary.dto.Meaning;
import com.marvin.vocabulary.dto.MeaningTranslation;
import java.util.List;
import org.junit.jupiter.api.Test;

class DictionaryEntryMapperTranslationsTest {

    private static final LookupSense SENSE = new LookupSense("A building.", null);

    @Test
    void mapShouldAttachTranslationsToTheirMeaningInGivenOrder() {
        final LookupWord house = new LookupWord("house", "a", List.of(
                new LookupEntry("noun", null, List.of(SENSE),
                        List.of(new LookupTranslation("Haus", "human abode", List.of("neuter")),
                                new LookupTranslation("Gebaeude", null, List.of()))),
                new LookupEntry("verb", null, List.of(SENSE),
                        List.of(new LookupTranslation("unterbringen", "to shelter", List.of())))));

        final List<Meaning> meanings = DictionaryEntryMapper.map(List.of(house)).get(0).meanings();

        assertEquals(List.of(new MeaningTranslation("Haus", "human abode", List.of("neuter")), new MeaningTranslation("Gebaeude", null, List.of())),
                meanings.get(0).translations());
        assertEquals(List.of(new MeaningTranslation("unterbringen", "to shelter", List.of())), meanings.get(1).translations());
    }

    @Test
    void mapShouldReturnEmptyTranslationsWhenEntryHasNone() {
        final LookupWord word = new LookupWord("stupendous", null, List.of(new LookupEntry("adj", null, List.of(SENSE))));

        final Meaning meaning = DictionaryEntryMapper.map(List.of(word)).get(0).meanings().get(0);

        assertTrue(meaning.translations().isEmpty());
    }

    @Test
    void lookupEntryWithoutTranslationsShouldDefaultToEmptyList() {
        assertTrue(new LookupEntry("noun", null, List.of(SENSE)).translations().isEmpty());
    }

    @Test
    void meaningWithoutTranslationsShouldDefaultToEmptyList() {
        assertTrue(new Meaning("Noun", List.of(), List.of(), List.of()).translations().isEmpty());
    }

    @Test
    void jsonContractShouldAddTranslationsAndKeepExistingFields() throws Exception {
        final LookupWord house = new LookupWord("house", "a", List.of(
                new LookupEntry("noun", "/haʊs/", List.of(new LookupSense("A structure.", "My house.")),
                        List.of(new LookupTranslation("Haus", "human abode", List.of("neuter"))))));
        final DictionaryEntry entry = DictionaryEntryMapper.map(List.of(house)).get(0);

        final JsonNode meaning = new ObjectMapper().valueToTree(entry).get("meanings").get(0);

        assertEquals("Noun", meaning.get("partOfSpeech").asText());
        assertEquals("A structure.", meaning.get("definitions").get(0).get("definition").asText());
        assertTrue(meaning.get("synonyms").isArray());
        assertTrue(meaning.get("antonyms").isArray());
        final JsonNode translation = meaning.get("translations").get(0);
        assertEquals("Haus", translation.get("word").asText());
        assertEquals("human abode", translation.get("senseHint").asText());
        assertEquals("neuter", translation.get("tags").get(0).asText());
        assertEquals(3, translation.size());
    }
}
