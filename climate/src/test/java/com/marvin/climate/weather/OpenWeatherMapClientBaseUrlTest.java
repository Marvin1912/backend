package com.marvin.climate.weather;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.net.URI;
import java.time.Clock;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

/** Verifies that {@link OpenWeatherMapClient} sends its requests to the configured base URL. */
@DisplayName("OpenWeatherMapClientBaseUrlTest")
class OpenWeatherMapClientBaseUrlTest {

    private static final String CUSTOM_BASE_URL = "http://localhost:18081";

    private final AtomicReference<URI> capturedUri = new AtomicReference<>();

    private WebClient.Builder capturingBuilder() {
        return WebClient.builder().exchangeFunction(request -> {
            capturedUri.set(request.url());
            return Mono.just(ClientResponse.create(HttpStatus.OK)
                    .header("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                    .body("{\"list\":[]}")
                    .build());
        });
    }

    @Test
    @DisplayName("uses the configured base URL")
    void usesConfiguredBaseUrl() {
        final OpenWeatherMapClient client = new OpenWeatherMapClient(capturingBuilder(), "key", 52.5, 13.4, Clock.systemUTC(), CUSTOM_BASE_URL);

        client.getForecast().collectList().block();

        assertEquals("localhost", capturedUri.get().getHost());
        assertEquals(18081, capturedUri.get().getPort());
        assertEquals("/data/2.5/forecast", capturedUri.get().getPath());
    }

    @Test
    @DisplayName("defaults to the OpenWeatherMap API when no base URL is given")
    void defaultsToOpenWeatherMapApi() {
        final OpenWeatherMapClient client = new OpenWeatherMapClient(capturingBuilder(), "key", 52.5, 13.4);

        client.getForecast().collectList().block();

        assertEquals("api.openweathermap.org", capturedUri.get().getHost());
    }
}
