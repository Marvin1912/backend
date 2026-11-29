package com.marvin.vocabulary.controller;

import static org.mockito.Mockito.when;

import com.marvin.vocabulary.dictionaryapi.DictionaryClient;
import com.marvin.vocabulary.dto.DictionaryEntry;
import com.marvin.vocabulary.service.FlashcardService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class FlashcardControllerWordQueryTest {

    @Mock
    private DictionaryClient dictionaryClient;
    @Mock
    private FlashcardService flashcardService;
    @InjectMocks
    private FlashcardController flashcardController;

    @Test
    void getWordByQueryShouldDelegateToDictionaryClient() {
        when(dictionaryClient.getWord("to dodge sb./sth.")).thenReturn(Mono.just(List.<DictionaryEntry>of()));

        StepVerifier.create(flashcardController.getWordByQuery("to dodge sb./sth."))
                .expectNext(List.of())
                .verifyComplete();
    }
}
