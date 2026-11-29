package com.marvin.vocabulary.dictionaryapi;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.marvin.vocabulary.exceptions.DictionaryApiException;
import com.marvin.vocabulary.exceptions.RateLimitExceededException;
import com.marvin.vocabulary.exceptions.WordNotFoundException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.ExchangeFunction;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class DictionaryClientFallbackTest {

    private static final String FOUND_BODY = "{\"en\":[{\"partOfSpeech\":\"Verb\",\"language\":\"English\","
            + "\"definitions\":[{\"definition\":\"to know\"}]}]}";

    private final List<String> requestedPaths = new ArrayList<>();

    private DictionaryClient clientWith(final Map<String, HttpStatus> statusByPath) {
        final ExchangeFunction exchange = request -> {
            final String path = request.url().getPath();
            requestedPaths.add(path);
            final HttpStatus status = statusByPath.getOrDefault(path, HttpStatus.NOT_FOUND);
            final ClientResponse.Builder builder = ClientResponse.create(status);
            if (status == HttpStatus.OK) {
                builder.header("Content-Type", MediaType.APPLICATION_JSON_VALUE).body(FOUND_BODY);
            }
            return Mono.just(builder.build());
        };
        final WebClient webClient = WebClient.builder().baseUrl("https://example.invalid").exchangeFunction(exchange).build();
        return new DictionaryClient(new WiktionaryResponseMapper(new HtmlCleaner()), webClient);
    }

    @Test
    void getWordShouldRetryWithFirstTokenWhenMultiTokenTermNotFound() {
        final DictionaryClient client = clientWith(Map.of("/page/definition/know", HttpStatus.OK));

        StepVerifier.create(client.getWord("to know sth. by heart"))
                .expectNextMatches(entries -> !entries.isEmpty())
                .verifyComplete();
        assertEquals(List.of("/page/definition/know by heart", "/page/definition/know"), requestedPaths);
    }

    @Test
    void getWordShouldPropagateOriginalNotFoundWhenFallbackAlsoFails() {
        final DictionaryClient client = clientWith(Map.of());

        StepVerifier.create(client.getWord("to know sth. by heart"))
                .expectErrorMatches(t -> t instanceof WordNotFoundException && t.getMessage().contains("'to know sth. by heart'"))
                .verify();
        assertEquals(2, requestedPaths.size());
    }

    @Test
    void getWordShouldNotRetryForSingleTokenTerm() {
        final DictionaryClient client = clientWith(Map.of());

        StepVerifier.create(client.getWord("know"))
                .expectError(WordNotFoundException.class)
                .verify();
        assertEquals(1, requestedPaths.size());
    }

    @Test
    void getWordShouldNotRetryOnRateLimit() {
        final DictionaryClient client = clientWith(Map.of("/page/definition/know by heart", HttpStatus.TOO_MANY_REQUESTS));

        StepVerifier.create(client.getWord("know by heart"))
                .expectError(RateLimitExceededException.class)
                .verify();
        assertEquals(1, requestedPaths.size());
    }

    @Test
    void getWordShouldNotRetryOnServerError() {
        final DictionaryClient client = clientWith(Map.of("/page/definition/steer clear of", HttpStatus.INTERNAL_SERVER_ERROR));

        StepVerifier.create(client.getWord("steer clear of"))
                .expectError(DictionaryApiException.class)
                .verify();
        assertEquals(1, requestedPaths.size());
    }
}
