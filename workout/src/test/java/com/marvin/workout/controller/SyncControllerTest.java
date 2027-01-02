package com.marvin.workout.controller;

import static org.assertj.core.api.Assertions.assertThat;

import com.marvin.workout.AbstractWorkoutDatabaseTest;
import java.util.Collections;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

// The assembled application omits empty values by default (module common), which the sync contract must not follow.
@TestPropertySource(properties = "spring.jackson.default-property-inclusion=non_empty")
class SyncControllerTest extends AbstractWorkoutDatabaseTest {

    @Test
    void syncsExerciseFromRawJson() {
        final UUID id = UUID.randomUUID();

        post("{\"cursor\":0,\"changes\":{\"exercises\":[" + exercise(id, "Dips", "2027-01-02T10:00:00.123Z") + "]}}")
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.results[0].status").isEqualTo("APPLIED")
                .jsonPath("$.changes.exercises[0].updatedAt").isEqualTo("2027-01-02T10:00:00.123Z");
    }

    @Test
    void missingChangesMeansPullOnly() {
        post("{\"cursor\":0}")
                .expectStatus().isOk()
                .expectBody()
                .json("{\"cursor\":0,\"hasMore\":false,\"results\":[],\"changes\":{\"exercises\":[],\"plans\":[],\"workouts\":[]}}", true);
    }

    @Test
    void emptyValuesStayInTheResponse() {
        final String plan = "{\"id\":\"" + UUID.randomUUID() + "\",\"name\":\"Plan\",\"position\":0,\"updatedAt\":\"2027-01-02T10:00:00Z\","
                + "\"exercises\":[{\"exerciseId\":\"" + UUID.randomUUID() + "\",\"sets\":[]}]}";

        post("{\"cursor\":0,\"changes\":{\"plans\":[" + plan + "]}}")
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.results[0].reason").hasJsonPath()
                .jsonPath("$.changes.plans[0].deletedAt").hasJsonPath()
                .jsonPath("$.changes.plans[0].exercises[0].sets").isArray();
    }

    @Test
    void malformedJsonIsBadRequest() {
        post("{\"cursor\":").expectStatus().isBadRequest();
    }

    @Test
    void tooManyChangesIsBadRequest() {
        final String exercises = IntStream.range(0, 51)
                .mapToObj(index -> exercise(UUID.randomUUID(), "Übung " + index, "2027-01-02T10:00:00Z"))
                .collect(Collectors.joining(","));

        post("{\"cursor\":0,\"changes\":{\"exercises\":[" + exercises + "]}}").expectStatus().isBadRequest();

        assertThat(count("exercise")).isZero();
    }

    @Test
    void oversizedBodyIsPayloadTooLarge() {
        // 50 workouts of maximum-size names exceed WebFlux's default limit of 256 KB for JSON bodies.
        final String sets = String.join(",", Collections.nCopies(50, "{\"reps\":999,\"weightKg\":9999.99}"));
        final String performed = "{\"exerciseId\":\"" + UUID.randomUUID() + "\",\"exerciseName\":\"" + "a".repeat(120)
                + "\",\"sets\":[" + sets + "]}";
        final String exercises = String.join(",", Collections.nCopies(5, performed));
        final String workouts = IntStream.range(0, 50)
                .mapToObj(index -> "{\"id\":\"" + UUID.randomUUID() + "\",\"planName\":\"Plan\",\"startedAt\":\"2027-01-02T10:00:00Z\","
                        + "\"finishedAt\":\"2027-01-02T11:00:00Z\",\"updatedAt\":\"2027-01-02T11:00:00Z\",\"exercises\":[" + exercises + "]}")
                .collect(Collectors.joining(","));
        final String body = "{\"cursor\":0,\"changes\":{\"workouts\":[" + workouts + "]}}";
        assertThat(body.length()).isGreaterThan(256 * 1024);

        post(body).expectStatus().isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE);

        assertThat(count("workout")).isZero();
    }

    private WebTestClient.ResponseSpec post(final String body) {
        return client.post().uri("/workout/sync").contentType(MediaType.APPLICATION_JSON).bodyValue(body).exchange();
    }

    private int count(final String table) {
        return jdbc.sql("SELECT count(*) FROM workout." + table).query(Integer.class).single();
    }

    private static String exercise(final UUID id, final String name, final String updatedAt) {
        return "{\"id\":\"" + id + "\",\"name\":\"" + name + "\",\"updatedAt\":\"" + updatedAt + "\"}";
    }
}
