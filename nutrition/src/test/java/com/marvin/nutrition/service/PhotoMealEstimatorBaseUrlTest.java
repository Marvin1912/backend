package com.marvin.nutrition.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

/** Verifies that {@link PhotoMealEstimator} sends its requests to the configured Anthropic base URL. */
@DisplayName("PhotoMealEstimatorBaseUrlTest")
class PhotoMealEstimatorBaseUrlTest {

    private static final String CUSTOM_BASE_URL = "http://localhost:18080";

    private final AtomicReference<URI> capturedUri = new AtomicReference<>();

    private WebClient.Builder capturingBuilder() {
        return WebClient.builder().exchangeFunction(request -> {
            capturedUri.set(request.url());
            return Mono.just(ClientResponse.create(HttpStatus.OK)
                    .header("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                    .body("{\"content\":[]}")
                    .build());
        });
    }

    @Test
    @DisplayName("uses the configured base URL")
    void usesConfiguredBaseUrl() {
        final PhotoMealEstimator target = new PhotoMealEstimator(capturingBuilder(), "key", new ObjectMapper(), CUSTOM_BASE_URL);

        target.estimateFromPhoto(new byte[] {1, 2, 3}, null).onErrorResume(e -> Mono.empty()).block();

        assertEquals(URI.create(CUSTOM_BASE_URL + "/v1/messages"), capturedUri.get());
    }

    @Test
    @DisplayName("defaults to the Anthropic API when no base URL is given")
    void defaultsToAnthropicApi() {
        final PhotoMealEstimator target = new PhotoMealEstimator(capturingBuilder(), "key", new ObjectMapper());

        target.estimateFromPhoto(new byte[] {1, 2, 3}, null).onErrorResume(e -> Mono.empty()).block();

        assertEquals(URI.create("https://api.anthropic.com/v1/messages"), capturedUri.get());
    }
}
