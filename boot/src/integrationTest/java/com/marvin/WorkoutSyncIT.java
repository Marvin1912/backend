package com.marvin;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/** Synchronisiert Uebung, Plan und Training ueber die REST-API der Gesamtanwendung und liest sie auf einem neuen Geraet wieder aus. */
class WorkoutSyncIT extends AbstractIntegrationTest {

    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 1, 2, 3};

    @BeforeEach
    void cleanDatabase() {
        truncateDataTables();
    }

    @Test
    void uploadsImageSyncsWorkoutAndRestoresOnNewDevice() {
        final UUID imageId = UUID.randomUUID();
        final UUID exerciseId = UUID.randomUUID();
        final UUID planId = UUID.randomUUID();
        final UUID workoutId = UUID.randomUUID();
        final UUID invalidId = UUID.randomUUID();

        webTestClient.put().uri("/workout/images/" + imageId).contentType(MediaType.IMAGE_JPEG).bodyValue(JPEG).exchange()
                .expectStatus().isNoContent();

        final JsonNode sent = sync("""
                {"cursor": 0, "changes": {
                  "exercises": [
                    {"id": "%1$s", "name": "Bankdrücken", "imageId": "%2$s", "updatedAt": "2027-01-02T10:00:00.123Z"},
                    {"id": "%5$s", "name": "", "updatedAt": "2027-01-02T10:00:00Z"}],
                  "plans": [
                    {"id": "%3$s", "name": "Oberkörper", "position": 0, "updatedAt": "2027-01-02T10:00:00Z",
                     "exercises": [{"exerciseId": "%1$s", "sets": [{"targetReps": 8, "targetWeightKg": 62.5}]}]}],
                  "workouts": [
                    {"id": "%4$s", "planId": "%3$s", "planName": "Oberkörper", "startedAt": "2027-01-02T10:00:00Z",
                     "finishedAt": "2027-01-02T11:00:00Z", "updatedAt": "2027-01-02T11:00:00Z",
                     "exercises": [{"exerciseId": "%1$s", "exerciseName": "Bankdrücken", "sets": [{"reps": 8, "weightKg": 62.5}]}]}]
                }}
                """.formatted(exerciseId, imageId, planId, workoutId, invalidId));

        assertThat(sent.get("results")).extracting(result -> result.get("status").asText())
                .containsExactly("APPLIED", "REJECTED", "APPLIED", "APPLIED");
        assertThat(sent.get("results").get(1).get("id").asText()).isEqualTo(invalidId.toString());
        assertThat(sent.get("results").get(1).get("reason").asText()).isEqualTo("Name muss 1 bis 120 Zeichen lang sein");

        final JsonNode restored = sync("{\"cursor\": 0}");

        final JsonNode changes = restored.get("changes");
        assertThat(changes.get("exercises")).extracting(entry -> entry.get("id").asText()).containsExactly(exerciseId.toString());
        assertThat(changes.get("plans")).extracting(entry -> entry.get("id").asText()).containsExactly(planId.toString());
        assertThat(changes.get("workouts")).extracting(entry -> entry.get("id").asText()).containsExactly(workoutId.toString());
        assertThat(changes.get("exercises").get(0).get("updatedAt").asText()).isEqualTo("2027-01-02T10:00:00.123Z");
        assertThat(changes.get("workouts").get(0).get("exercises").get(0).get("sets").get(0).get("reps").asInt()).isEqualTo(8);
        assertThat(changes.get("workouts").get(0).get("exercises").get(0).get("sets").get(0).get("weightKg").decimalValue())
                .isEqualByComparingTo("62.5");

        final byte[] image = webTestClient.get()
                .uri("/workout/images/" + changes.get("exercises").get(0).get("imageId").asText())
                .exchange()
                .expectStatus().isOk()
                .expectHeader().contentType(MediaType.IMAGE_JPEG)
                .expectBody(byte[].class).returnResult().getResponseBody();
        assertThat(image).isEqualTo(JPEG);
    }

    @Test
    void unreadableEntriesDoNotBlockOthers() {
        final UUID unknownField = UUID.randomUUID();

        final JsonNode sent = sync("""
                {"cursor": 0, "changes": {"exercises": [
                  {"id": "%s", "name": "Dips", "updatedAt": "2027-01-02T10:00:00Z"},
                  {"id": "%s", "name": "Rudern", "updatedAt": "2027-01-02T10:00:00Z", "dirty": 1},
                  {"id": "no-uuid", "name": "Kniebeuge", "updatedAt": "2027-01-02T10:00:00Z"},
                  {"id": "%s", "name": "Klimmzug", "updatedAt": "2027-01-02T10:00:00Z"}]}}
                """.formatted(UUID.randomUUID(), unknownField, UUID.randomUUID()));

        assertThat(sent.get("results")).extracting(result -> result.get("status").asText())
                .containsExactly("APPLIED", "REJECTED", "REJECTED", "APPLIED");
        assertThat(sent.get("results").get(1).get("id").asText()).isEqualTo(unknownField.toString());
        assertThat(sent.get("results").get(1).get("reason").asText()).isEqualTo("Ungültiges Format");
        assertThat(sent.get("results").get(2).get("id").isNull()).isTrue();
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM workout.exercise", Integer.class)).isEqualTo(2);
    }

    @Test
    void pullFromEmptyDatabaseReturnsAllFields() {
        assertThat(sync("{\"cursor\": 0}")).isEqualTo(parseJson(
                "{\"cursor\":0,\"hasMore\":false,\"results\":[],\"changes\":{\"exercises\":[],\"plans\":[],\"workouts\":[]}}"));
    }

    private JsonNode sync(final String body) {
        return parseJson(webTestClient.post().uri("/workout/sync").contentType(MediaType.APPLICATION_JSON).bodyValue(body).exchange()
                .expectStatus().isOk()
                .expectBody(String.class).returnResult().getResponseBody());
    }
}
