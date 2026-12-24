package com.marvin;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.WebClient;

/** Liest Sensorwerte aus InfluxDB und Prognosen von WireMock (OpenWeatherMap und met.no) ueber die Klima-Endpunkte. */
class ClimateIT extends AbstractIntegrationTest {

    @BeforeEach
    void prepare() {
        resetWireMockJournal();
    }

    @Test
    void readingsComeFromInfluxDb() {
        WebClient.create(INFLUX_URL).post()
                .uri(uri -> uri.path("/api/v2/write").queryParam("org", "wildfly_domain").queryParam("bucket", "sensor_data").build())
                .header("Authorization", "Token " + INFLUX_TOKEN)
                .bodyValue("°C,entity_id=draussen_temperature value=7.5\n%,entity_id=draussen_humidity value=81.0\n")
                .retrieve().toBodilessEntity().block();

        final JsonNode readings = parseJson(webTestClient.get().uri("/climate/readings").exchange()
                .expectStatus().isOk()
                .expectBody(String.class).returnResult().getResponseBody());

        assertThat(readings).isNotEmpty();
        assertThat(readings.get(0).get("sensorId").asText()).isEqualTo("draussen_temperature");
        assertThat(readings.get(0).get("temperatureC").asDouble()).isEqualTo(7.5);
        assertThat(readings.get(0).get("humidityPct").asDouble()).isEqualTo(81.0);
    }

    @Test
    void hourlyForecastComesFromOpenWeatherMapStub() {
        final JsonNode forecast = parseJson(webTestClient.get().uri("/climate/forecast/hourly").accept(MediaType.APPLICATION_JSON).exchange()
                .expectStatus().isOk()
                .expectBody(String.class).returnResult().getResponseBody());

        assertThat(forecast).hasSize(3);
        assertThat(wireMockRequests("/data/2.5/forecast")).hasSize(1);
    }

    @Test
    void weatherSensitivityUsesMetNoStub() {
        webTestClient.get().uri("/climate/weather-sensitivity").exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.level").isNotEmpty()
                .jsonPath("$.trend").isNotEmpty();
        // met.no wird beim Start (WeatherSensitivityHistoryScheduler) abgerufen und danach bis "Expires" gecacht,
        // deshalb ist hier kein weiterer Request im Journal zu erwarten.
    }
}
