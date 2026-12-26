package com.marvin;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.web.reactive.function.BodyInserters;

/** Faelligkeitssignale der Pflanzen ({@code water_plant}, {@code fertilize_plant}) ueber REST und /actuator/prometheus. */
class PlantDueSignalsIT extends AbstractIntegrationTest {

    private static final LocalDate TODAY = LocalDate.now();
    /** Tag in der Duengesaison des Vorjahres: alles davon Abgeleitete ist ueberfaellig. */
    private static final LocalDate LONG_AGO = LocalDate.of(TODAY.getYear() - 1, 5, 1);

    @BeforeEach
    void cleanDatabase() {
        truncateDataTables();
    }

    @Test
    void createdPlantHasNextDatesAndSignalsUntilItIsTickedOff() {
        final String name = uniqueName();
        final String location = createPlant(name, LONG_AGO);

        final JsonNode plant = readPlant(location);
        assertThat(plant.get("nextWateredDate").asText()).isEqualTo(LONG_AGO.plusDays(7).toString());
        assertThat(plant.get("nextFertilizedDate").isNull()).isFalse();
        assertThat(signal("water_plant", name)).isEqualTo(1.0);
        assertThat(signal("fertilize_plant", name)).isEqualTo(1.0);

        webTestClient.patch().uri(location + "/fertilized?last-fertilized=" + TODAY).exchange().expectStatus().isOk();
        assertThat(signal("fertilize_plant", name)).isEqualTo(0.0);
        assertThat(signal("water_plant", name)).isEqualTo(1.0);

        webTestClient.patch().uri(location + "/watered?last-watered=" + TODAY).exchange().expectStatus().isOk();
        assertThat(signal("water_plant", name)).isEqualTo(0.0);
        assertThat(signal("fertilize_plant", name)).isEqualTo(0.0);
    }

    @Test
    void renamingAndDeletingAPlantRemovesTheOldSeries() {
        final String name = uniqueName();
        final String renamed = uniqueName();
        final String location = createPlant(name, LONG_AGO);
        final long id = Long.parseLong(location.substring(location.lastIndexOf('/') + 1));

        webTestClient.put().uri("/plants").contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""
                        {"id": %d, "name": "%s", "species": "Testart", "description": "Integrationstest", "location": "KITCHEN",
                         "wateringFrequency": 7, "lastWateredDate": "%s", "fertilizingFrequency": 30, "lastFertilizedDate": "%s"}
                        """.formatted(id, renamed, TODAY, TODAY))
                .exchange().expectStatus().isNoContent();

        assertThat(signal("water_plant", name)).isNull();
        assertThat(signal("fertilize_plant", name)).isNull();
        assertThat(signal("water_plant", renamed)).isEqualTo(0.0);
        assertThat(signal("fertilize_plant", renamed)).isEqualTo(0.0);

        webTestClient.delete().uri(location).exchange().expectStatus().isNoContent();

        assertThat(signal("water_plant", renamed)).isNull();
        assertThat(signal("fertilize_plant", renamed)).isNull();
    }

    @Test
    void backfillMigrationComputesTheSameNextDatesAsTheApplication() throws IOException {
        final List<PlantDates> cases = List.of(
                new PlantDates(7, "2026-06-01", 10, "2026-06-01"),
                new PlantDates(5, "2026-06-01", 10, "2026-06-01"),
                new PlantDates(7, "2026-06-20", 10, "2026-06-01"),
                new PlantDates(7, "2026-10-25", 7, "2026-10-25"),
                new PlantDates(7, "2026-12-20", 30, "2026-12-20"),
                new PlantDates(7, "2026-01-20", 14, "2026-01-20"),
                new PlantDates(9, "2026-04-02", 45, "2026-03-01"));
        final List<String> expected = cases.stream().map(dates -> nextDates(createPlant(dates))).toList();
        jdbcTemplate.update("UPDATE plants.plant SET next_watered_date = NULL, next_fertilized_date = NULL");

        final String migration = new ClassPathResource("db/migration/plants/V1_11__backfill_plant_next_dates.sql")
                .getContentAsString(StandardCharsets.UTF_8);
        jdbcTemplate.execute(migration);

        final List<String> actual = jdbcTemplate.query(
                "SELECT next_watered_date, next_fertilized_date FROM plants.plant ORDER BY id",
                (row, index) -> row.getDate(1) + " " + row.getDate(2));
        assertThat(actual).isEqualTo(expected);

        final Date kept = Date.valueOf("2030-01-01");
        jdbcTemplate.update("UPDATE plants.plant SET next_watered_date = ?, next_fertilized_date = ?", kept, kept);
        jdbcTemplate.execute(migration);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM plants.plant WHERE next_watered_date <> ? OR next_fertilized_date <> ?",
                Integer.class, kept, kept)).isZero();
    }

    private String nextDates(final String location) {
        final JsonNode plant = readPlant(location);
        return plant.get("nextWateredDate").asText() + " " + plant.get("nextFertilizedDate").asText();
    }

    private String createPlant(final String name, final LocalDate last) {
        return createPlant(name, new PlantDates(7, last.toString(), 30, last.toString()));
    }

    private String createPlant(final PlantDates dates) {
        return createPlant(uniqueName(), dates);
    }

    private String createPlant(final String name, final PlantDates dates) {
        final MultipartBodyBuilder body = new MultipartBodyBuilder();
        body.part("plant", """
                {"name": "%s", "species": "Testart", "description": "Integrationstest", "location": "KITCHEN",
                 "wateringFrequency": %d, "lastWateredDate": "%s", "nextWateredDate": null,
                 "fertilizingFrequency": %d, "lastFertilizedDate": "%s", "nextFertilizedDate": null}
                """.formatted(name, dates.wateringFrequency(), dates.lastWatered(), dates.fertilizingFrequency(),
                dates.lastFertilized()), MediaType.APPLICATION_JSON);
        return webTestClient.post().uri("/plants")
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(BodyInserters.fromMultipartData(body.build()))
                .exchange()
                .expectStatus().isCreated()
                .returnResult(Void.class)
                .getResponseHeaders().getFirst(HttpHeaders.LOCATION);
    }

    private JsonNode readPlant(final String location) {
        return parseJson(webTestClient.get().uri(location).exchange()
                .expectStatus().isOk()
                .expectBody(String.class).returnResult().getResponseBody());
    }

    private Double signal(final String metric, final String plantName) {
        final String scrape = webTestClient.get().uri("/actuator/prometheus").exchange()
                .expectStatus().isOk()
                .expectBody(String.class).returnResult().getResponseBody();
        final Matcher matcher = Pattern.compile("(?m)^" + metric + "\\{plant=\"" + Pattern.quote(plantName) + "\",?} (\\S+)$")
                .matcher(scrape);
        return matcher.find() ? Double.valueOf(matcher.group(1)) : null;
    }

    private static String uniqueName() {
        return "Pflanze-" + UUID.randomUUID();
    }

    private record PlantDates(int wateringFrequency, String lastWatered, int fertilizingFrequency, String lastFertilized) {
    }
}
