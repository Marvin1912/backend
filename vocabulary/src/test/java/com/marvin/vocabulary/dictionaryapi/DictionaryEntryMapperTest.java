package com.marvin.vocabulary.dictionaryapi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.marvin.vocabulary.dto.DictionaryEntry;
import com.marvin.vocabulary.dto.Phonetic;
import java.util.List;
import org.junit.jupiter.api.Test;

class DictionaryEntryMapperTest {

    private static LookupSense sense(final String gloss, final String example) {
        return new LookupSense(gloss, example);
    }

    @Test
    void mapShouldBuildOneEntryPerWordWithMeaningPerEntry() {
        final LookupWord house = new LookupWord("house", "a", List.of(
                new LookupEntry("noun", "/haʊs/", List.of(sense("A building.", "My house."), sense("A family.", null))),
                new LookupEntry("verb", "/haʊz/", List.of(sense("To shelter.", null)))));

        final List<DictionaryEntry> result = DictionaryEntryMapper.map(List.of(house));

        assertEquals(1, result.size());
        final DictionaryEntry entry = result.get(0);
        assertEquals("house", entry.word());
        assertEquals("a", entry.article());
        assertEquals(2, entry.meanings().size());
        assertEquals("Noun", entry.meanings().get(0).partOfSpeech());
        assertEquals("Verb", entry.meanings().get(1).partOfSpeech());
        assertEquals("A building.", entry.meanings().get(0).definitions().get(0).definition());
        assertEquals("My house.", entry.meanings().get(0).definitions().get(0).example());
        assertNull(entry.meanings().get(0).definitions().get(1).example());
        assertTrue(entry.meanings().get(0).definitions().get(0).synonyms().isEmpty());
        assertTrue(entry.meanings().get(0).definitions().get(0).antonyms().isEmpty());
        assertTrue(entry.meanings().get(0).synonyms().isEmpty());
        assertTrue(entry.meanings().get(0).antonyms().isEmpty());
    }

    @Test
    void mapShouldUseFirstIpaAndDeduplicatePhonetics() {
        final LookupWord word = new LookupWord("run", null, List.of(
                new LookupEntry("noun", null, List.of(sense("a", null))),
                new LookupEntry("verb", "/ɹʌn/", List.of(sense("b", null))),
                new LookupEntry("adj", "/ɹʌn/", List.of(sense("c", null))),
                new LookupEntry("adv", "/x/", List.of(sense("d", null)))));

        final DictionaryEntry entry = DictionaryEntryMapper.map(List.of(word)).get(0);

        assertEquals("/ɹʌn/", entry.phonetic());
        assertEquals(List.of("/ɹʌn/", "/x/"), entry.phonetics().stream().map(Phonetic::text).toList());
        assertNull(entry.article());
    }

    @Test
    void mapShouldSetEmptyPhoneticsWhenNoIpa() {
        final LookupWord word = new LookupWord("x", null, List.of(new LookupEntry("noun", null, List.of(sense("a", null)))));

        final DictionaryEntry entry = DictionaryEntryMapper.map(List.of(word)).get(0);

        assertNull(entry.phonetic());
        assertTrue(entry.phonetics().isEmpty());
    }

    @Test
    void mapShouldSetLicenseAndEncodedSourceUrl() {
        final LookupWord word = new LookupWord("to take", null, List.of(new LookupEntry("verb", null, List.of(sense("a", null)))));

        final DictionaryEntry entry = DictionaryEntryMapper.map(List.of(word)).get(0);

        assertEquals("CC BY-SA 4.0", entry.license().name());
        assertEquals("https://creativecommons.org/licenses/by-sa/4.0/", entry.license().url());
        assertEquals(List.of("https://en.wiktionary.org/wiki/to%20take"), entry.sourceUrls());
    }

    @Test
    void mapShouldKeepOrderOfWordsAndSkipEntriesWithoutSenses() {
        final LookupWord first = new LookupWord("March", null, List.of(new LookupEntry("name", null, List.of(sense("a month", null)))));
        final LookupWord second = new LookupWord("march", null, List.of(
                new LookupEntry("verb", null, List.of()), new LookupEntry("noun", null, List.of(sense("a walk", null)))));

        final List<DictionaryEntry> result = DictionaryEntryMapper.map(List.of(first, second));

        assertEquals(List.of("March", "march"), result.stream().map(DictionaryEntry::word).toList());
        assertEquals(1, result.get(1).meanings().size());
        assertEquals("Noun", result.get(1).meanings().get(0).partOfSpeech());
    }
}
