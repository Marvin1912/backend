package com.marvin.vocabulary.dictionaryapi;

import com.marvin.vocabulary.exceptions.InvalidWordException;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import reactor.test.StepVerifier;

class DictionaryClientPlaceholderTest {

    private final DictionaryClient client = new DictionaryClient(Mockito.mock(DictionaryRepository.class));

    @Test
    void getWordShouldRejectInvalidTermAfterNormalizationUsingOriginalInMessage() {
        StepVerifier.create(client.getWord("sb. test123"))
                .expectErrorMatches(t -> t instanceof InvalidWordException && t.getMessage().contains("'sb. test123'"))
                .verify();
    }

    @Test
    void getWordShouldRejectWordConsistingOnlyOfPlaceholders() {
        StepVerifier.create(client.getWord("sb./sth."))
                .expectErrorMatches(t -> t instanceof InvalidWordException && t.getMessage().contains("'sb./sth.'"))
                .verify();
    }
}
