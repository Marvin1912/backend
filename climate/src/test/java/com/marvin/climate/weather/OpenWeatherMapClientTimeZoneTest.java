package com.marvin.climate.weather;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

/** Verifies that the UTC times of OpenWeatherMap are converted to the configured local time. */
@DisplayName("OpenWeatherMapClientTimeZoneTest")
class OpenWeatherMapClientTimeZoneTest {

    private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");

    private static OpenWeatherMapClient client(final String now, final String... dtTxts) {
        final String json = List.of(dtTxts).stream()
                .map(dtTxt -> "{\"dt_txt\":\"" + dtTxt + "\",\"main\":{\"temp\":1.0,\"humidity\":50}}")
                .collect(Collectors.joining(",", "{\"list\":[", "]}"));
        final WebClient.Builder builder = WebClient.builder().exchangeFunction(request -> Mono.just(
                ClientResponse.create(HttpStatus.OK)
                        .header("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                        .body(json)
                        .build()));
        final Clock clock = Clock.fixed(Instant.parse(now), ZoneOffset.UTC);
        return new OpenWeatherMapClient(builder, "key", 52.5, 13.4, clock, "http://localhost", BERLIN);
    }

    private static List<LocalDateTime> hourlyTimes(final OpenWeatherMapClient client) {
        return client.getHourlyForecast().map(HourlyWeatherForecast::dateTime).collectList().block();
    }

    @Test
    @DisplayName("returns winter time (UTC+1)")
    void convertsToWinterTime() {
        final OpenWeatherMapClient client = client("2026-01-10T10:00:00Z", "2026-01-10 09:00:00", "2026-01-10 12:00:00");

        assertEquals(List.of(LocalDateTime.of(2026, 1, 10, 13, 0)), hourlyTimes(client));
    }

    @Test
    @DisplayName("returns summer time (UTC+2)")
    void convertsToSummerTime() {
        final OpenWeatherMapClient client = client("2026-07-10T10:00:00Z", "2026-07-10 12:00:00", "2026-07-10 15:00:00");

        assertEquals(List.of(LocalDateTime.of(2026, 7, 10, 14, 0), LocalDateTime.of(2026, 7, 10, 17, 0)), hourlyTimes(client));
    }

    @Test
    @DisplayName("groups days by local date and picks the entry closest to local midday")
    void groupsDaysByLocalDate() {
        final OpenWeatherMapClient client = client("2026-07-09T20:00:00Z", "2026-07-09 21:00:00", "2026-07-09 22:00:00");

        final List<LocalDate> dates = client.getForecast().map(WeatherForecast::date).collectList().block();

        assertEquals(List.of(LocalDate.of(2026, 7, 9), LocalDate.of(2026, 7, 10)), dates);
    }
}
