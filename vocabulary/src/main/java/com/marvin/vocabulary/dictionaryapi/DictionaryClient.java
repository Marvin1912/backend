package com.marvin.vocabulary.dictionaryapi;

import com.marvin.vocabulary.dto.DictionaryEntry;
import com.marvin.vocabulary.exceptions.DictionaryApiException;
import com.marvin.vocabulary.exceptions.DictionaryServiceUnavailableException;
import com.marvin.vocabulary.exceptions.InvalidWordException;
import com.marvin.vocabulary.exceptions.RateLimitExceededException;
import com.marvin.vocabulary.exceptions.WordNotFoundException;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

@Component
public class DictionaryClient {

    private static final ParameterizedTypeReference<Map<String, List<WiktionaryResponseMapper.WiktionaryDefinition>>>
            WIKTIONARY_REFERENCE = new ParameterizedTypeReference<>() {
    };

    private final WebClient webClient;
    private final WiktionaryResponseMapper responseMapper;

    @Autowired
    public DictionaryClient(WiktionaryResponseMapper responseMapper) {
        this(responseMapper, WebClient.builder()
                .baseUrl("https://en.wiktionary.org/api/rest_v1")
                .build());
    }

    DictionaryClient(WiktionaryResponseMapper responseMapper, WebClient webClient) {
        this.responseMapper = responseMapper;
        this.webClient = webClient;
    }

    public Mono<List<DictionaryEntry>> getWord(String word) {
        if (word == null || word.trim().isEmpty()) {
            return Mono.error(new InvalidWordException(word));
        }

        final String term = LookupTermNormalizer.normalize(word);
        if (!term.matches("^[a-zA-Z\\s-]+$")) {
            return Mono.error(new InvalidWordException(word));
        }

        final String[] tokens = term.split("\\s+");
        if (tokens.length <= 1) {
            return fetch(term, word);
        }
        return fetch(term, word).onErrorResume(
                WordNotFoundException.class,
                original -> fetch(tokens[0], word).onErrorResume(WordNotFoundException.class, ignored -> Mono.error(original))
        );
    }

    private Mono<List<DictionaryEntry>> fetch(String term, String word) {
        return webClient.get()
                .uri("/page/definition/" + term)
                .retrieve()
                .onStatus(
                        HttpStatus.NOT_FOUND::equals,
                        response -> Mono.error(new WordNotFoundException(word))
                )
                .onStatus(
                        HttpStatus.TOO_MANY_REQUESTS::equals,
                        response -> Mono.error(new RateLimitExceededException())
                )
                .onStatus(
                        HttpStatus.SERVICE_UNAVAILABLE::equals,
                        response -> Mono.error(new DictionaryServiceUnavailableException())
                )
                .onStatus(
                        HttpStatus.BAD_REQUEST::equals,
                        response -> Mono.error(new InvalidWordException(word))
                )
                .onStatus(
                        HttpStatusCode::is4xxClientError,
                        response -> Mono.error(new DictionaryApiException(
                                "Client error occurred while fetching dictionary entry for word: "
                                        + word,
                                response.statusCode().value(),
                                "CLIENT_ERROR"
                        ))
                )
                .onStatus(
                        HttpStatusCode::is5xxServerError,
                        response -> Mono.error(new DictionaryApiException(
                                "Server error occurred while fetching dictionary entry for word: "
                                        + word,
                                response.statusCode().value(),
                                "SERVER_ERROR"
                        ))
                )
                .bodyToMono(WIKTIONARY_REFERENCE)
                .map(response -> responseMapper.mapToDictionaryEntries(term, response))
                .onErrorMap(Exception.class, ex -> {
                    if (ex instanceof DictionaryApiException) {
                        return ex;
                    }
                    return new DictionaryApiException(
                            "Unexpected error occurred while fetching dictionary entry for word: "
                                    + word,
                            500,
                            "UNEXPECTED_ERROR"
                    );
                });
    }

}
