package com.marvin.vocabulary.dictionaryapi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.marvin.vocabulary.dto.DictionaryEntry;
import com.marvin.vocabulary.exceptions.InvalidWordException;
import com.marvin.vocabulary.exceptions.WordNotFoundException;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class DictionaryLookupTest {

    @Mock
    private DictionaryRepository repository;

    private DictionaryClient client;

    @BeforeEach
    void setUp() {
        client = new DictionaryClient(repository);
    }

    private static LookupWord word(final String text) {
        return new LookupWord(text, null, List.of(new LookupEntry("noun", null, List.of(new LookupSense("g", null)))));
    }

    @Test
    void getWordShouldReturnMappedEntries() {
        when(repository.findByTerm("house")).thenReturn(List.of(word("house")));

        StepVerifier.create(client.getWord("house"))
                .assertNext(entries -> assertEquals("house", entries.get(0).word()))
                .verifyComplete();
    }

    @Test
    void getWordShouldNormalizePlaceholdersBeforeLookup() {
        when(repository.findByTerm("take into account")).thenReturn(List.of(word("take into account")));

        StepVerifier.create(client.getWord("to take sth. into account"))
                .assertNext(entries -> assertEquals(1, entries.size()))
                .verifyComplete();
    }

    @Test
    void getWordShouldFallBackToFirstTokenWhenMultiWordTermNotFound() {
        when(repository.findByTerm("take care")).thenReturn(List.of());
        when(repository.findByTerm("take")).thenReturn(List.of(word("take")));

        StepVerifier.create(client.getWord("take care"))
                .assertNext(entries -> assertEquals("take", entries.get(0).word()))
                .verifyComplete();
    }

    @Test
    void getWordShouldFailWithOriginalWordWhenNothingFound() {
        when(repository.findByTerm("foo bar")).thenReturn(List.of());
        when(repository.findByTerm("foo")).thenReturn(List.of());

        StepVerifier.create(client.getWord("foo bar"))
                .expectErrorSatisfies(e -> assertEquals("The word 'foo bar' was not found in the dictionary.", e.getMessage()))
                .verify();
    }

    @Test
    void getWordShouldNotFallBackForSingleToken() {
        when(repository.findByTerm("xyz")).thenReturn(List.of());

        StepVerifier.create(client.getWord("xyz")).expectError(WordNotFoundException.class).verify();
        verify(repository, never()).findByTerm("other");
    }

    @Test
    void getWordShouldRejectInvalidInputWithoutQuerying() {
        StepVerifier.create(client.getWord("abc123")).expectError(InvalidWordException.class).verify();
        StepVerifier.create(client.getWord(" ")).expectError(InvalidWordException.class).verify();
        StepVerifier.create(client.getWord(null)).expectError(InvalidWordException.class).verify();
        verify(repository, never()).findByTerm("abc123");
    }

    @Test
    void getWordShouldReturnListType() {
        when(repository.findByTerm("a")).thenReturn(List.of(word("a")));
        final List<DictionaryEntry> result = client.getWord("a").block();
        assertEquals(1, result.size());
    }
}
