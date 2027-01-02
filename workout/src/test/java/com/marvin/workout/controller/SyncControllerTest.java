package com.marvin.workout.controller;

import static org.assertj.core.api.Assertions.assertThat;

import com.marvin.workout.AbstractWorkoutDatabaseTest;
import com.marvin.workout.dto.SyncResponse;
import com.marvin.workout.dto.SyncResultDTO;
import com.marvin.workout.dto.SyncStatus;
import java.util.Collections;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

// The assembled application omits empty values by default (module common), which the sync contract must not follow.
@TestPropertySource(properties = "spring.jackson.default-property-inclusion=non_empty")
@ExtendWith(OutputCaptureExtension.class)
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

    @Test
    void unreadableEntriesDoNotBlockOthers(final CapturedOutput output) {
        final UUID first = UUID.randomUUID();
        final UUID unknownField = UUID.randomUUID();
        final UUID last = UUID.randomUUID();
        final UUID plan = UUID.randomUUID();
        final UUID workout = UUID.randomUUID();
        final String exercises = String.join(",",
                exercise(first, "A", "2027-01-02T10:00:00Z"),
                "{\"id\":\"" + unknownField + "\",\"name\":\"B\",\"updatedAt\":\"2027-01-02T10:00:00Z\",\"colour\":\"geheim\"}",
                "{\"id\":\"no-uuid\",\"name\":\"C\",\"updatedAt\":\"2027-01-02T10:00:00Z\"}",
                "null",
                "5",
                exercise(last, "D", "2027-01-02T10:00:00Z"));
        final String plans = "{\"id\":\"" + plan + "\",\"name\":\"Plan\",\"position\":0,\"exercises\":[],\"updatedAt\":\"yesterday\"}";
        final String workouts = "{\"id\":\"" + workout + "\",\"planName\":\"Plan\",\"startedAt\":\"2027-01-02T10:00:00Z\","
                + "\"finishedAt\":\"2027-01-02T11:00:00Z\",\"updatedAt\":\"2027-01-02T11:00:00Z\",\"exercises\":[]}";

        final SyncResponse response = post("{\"cursor\":0,\"changes\":{\"exercises\":[" + exercises + "],\"plans\":[" + plans
                + "],\"workouts\":[" + workouts + "]}}")
                .expectStatus().isOk()
                .expectBody(SyncResponse.class).returnResult().getResponseBody();

        assertThat(response.results()).containsExactly(
                new SyncResultDTO(first, SyncStatus.APPLIED, null),
                new SyncResultDTO(unknownField, SyncStatus.REJECTED, "Ungültiges Format"),
                new SyncResultDTO(null, SyncStatus.REJECTED, "Ungültiges Format"),
                new SyncResultDTO(null, SyncStatus.REJECTED, "Eintrag fehlt"),
                new SyncResultDTO(null, SyncStatus.REJECTED, "Ungültiges Format"),
                new SyncResultDTO(last, SyncStatus.APPLIED, null),
                new SyncResultDTO(plan, SyncStatus.REJECTED, "Ungültiges Format"),
                new SyncResultDTO(workout, SyncStatus.APPLIED, null));
        assertThat(count("exercise")).isEqualTo(2);
        assertThat(output.getOut().lines().filter(line -> line.contains("Rejected record")))
                .hasSize(5)
                .allMatch(line -> line.contains("WARN"))
                .noneMatch(line -> line.contains("geheim"))
                .anyMatch(line -> line.contains("Rejected record " + unknownField + ": Ungültiges Format"))
                .anyMatch(line -> line.contains("Rejected record null: Eintrag fehlt"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "{\"reps\":8.9}",
        "{\"reps\":99999999999}",
        "{\"reps\":8,\"weightKg\":62.50000000000000001}",
        "{\"reps\":8,\"weightKg\":\"62,5\"}",
        "{\"reps\":8,\"weight\":62.5}"})
    void rejectsSetThatCannotBeStoredAsSent(final String set) {
        final String workout = "{\"id\":\"" + UUID.randomUUID() + "\",\"planName\":\"Plan\",\"startedAt\":\"2027-01-02T10:00:00Z\","
                + "\"finishedAt\":\"2027-01-02T11:00:00Z\",\"updatedAt\":\"2027-01-02T11:00:00Z\",\"exercises\":[{\"exerciseId\":\""
                + UUID.randomUUID() + "\",\"exerciseName\":\"Dips\",\"sets\":[" + set + "]}]}";

        post("{\"cursor\":0,\"changes\":{\"workouts\":[" + workout + "]}}")
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.results[0].status").isEqualTo("REJECTED");

        assertThat(count("workout")).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "{\"cursor\":0,\"change\":{}}",
        "{\"cursor\":0,\"changes\":{\"exercise\":[]}}",
        "{\"cursor\":0,\"changes\":{\"exercises\":{}}}", "{\"cursor\":1.5}", "null", ""})
    void unreadableRequestIsBadRequest(final String body) {
        post(body).expectStatus().isBadRequest();
    }

    @Test
    void tooManyUnreadableChangesIsBadRequest() {
        final String exercises = exercise(UUID.randomUUID(), "A", "2027-01-02T10:00:00Z") + ",5".repeat(50);

        post("{\"cursor\":0,\"changes\":{\"exercises\":[" + exercises + "]}}").expectStatus().isBadRequest();

        assertThat(count("exercise")).isZero();
    }

    @Test
    void invalidInputIsLogged(final CapturedOutput output) {
        post("{\"cursor\":").expectStatus().isBadRequest();

        assertThat(output.getOut().lines().filter(line -> line.contains("WARN") && line.contains("WorkoutExceptionHandler"))).hasSize(1);
        assertThat(output).contains("java.lang.IllegalArgumentException");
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
