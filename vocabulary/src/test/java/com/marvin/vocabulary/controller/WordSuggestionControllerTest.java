package com.marvin.vocabulary.controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.generated.deepl.api.TranslateTextApi;
import com.marvin.vocabulary.dictionaryapi.DictionaryClient;
import com.marvin.vocabulary.dto.WordSuggestion;
import com.marvin.vocabulary.service.FlashcardService;
import com.marvin.vocabulary.suggestion.InvalidSuggestionRequestException;
import com.marvin.vocabulary.suggestion.WordSuggestionService;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

@ExtendWith(MockitoExtension.class)
class WordSuggestionControllerTest {

    @Mock
    private WordSuggestionService service;

    @Mock
    private DictionaryClient dictionaryClient;

    @Mock
    private FlashcardService flashcardService;

    @Mock
    private TranslateTextApi translateTextApi;

    private WebTestClient webTestClient;

    @BeforeEach
    void setUp() {
        // beide Controller registrieren: /vocabulary/words/suggestions darf nicht von GET /vocabulary/words/{word} abgefangen werden
        webTestClient = WebTestClient.bindToController(
                new WordSuggestionController(service),
                new FlashcardController(dictionaryClient, flashcardService, translateTextApi)).build();
    }

    @Test
    void shouldReturnSuggestionsAsJsonArray() {
        when(service.suggest("ho", 10)).thenReturn(Mono.just(List.of(
                new WordSuggestion("house", List.of("noun", "verb")),
                new WordSuggestion("home", List.of("noun")))));

        webTestClient.get().uri("/vocabulary/words/suggestions?prefix=ho&limit=10").exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.length()").isEqualTo(2)
                .jsonPath("$[0].word").isEqualTo("house")
                .jsonPath("$[0].partsOfSpeech[0]").isEqualTo("noun")
                .jsonPath("$[0].partsOfSpeech[1]").isEqualTo("verb")
                .jsonPath("$[1].word").isEqualTo("home");
        verifyNoInteractions(dictionaryClient, flashcardService);
    }

    @Test
    void shouldPassNullLimitWhenOmitted() {
        when(service.suggest("ho", null)).thenReturn(Mono.just(List.of()));

        webTestClient.get().uri("/vocabulary/words/suggestions?prefix=ho").exchange()
                .expectStatus().isOk()
                .expectBody().json("[]");
        verify(service).suggest("ho", null);
    }

    @Test
    void shouldReturnBadRequestForInvalidRequest() {
        when(service.suggest("ho%", null)).thenReturn(Mono.error(new InvalidSuggestionRequestException("bad")));

        webTestClient.get().uri(uri -> uri.path("/vocabulary/words/suggestions").queryParam("prefix", "ho%").build()).exchange()
                .expectStatus().isBadRequest()
                .expectBody().jsonPath("$.type").isEqualTo("INVALID_SUGGESTION_REQUEST");
    }

    @Test
    void shouldReturnBadRequestWhenPrefixMissing() {
        webTestClient.get().uri("/vocabulary/words/suggestions").exchange().expectStatus().isBadRequest();
    }

    @Test
    void shouldReturnBadRequestForNonNumericLimit() {
        webTestClient.get().uri("/vocabulary/words/suggestions?prefix=ho&limit=abc").exchange().expectStatus().isBadRequest();
    }
}
