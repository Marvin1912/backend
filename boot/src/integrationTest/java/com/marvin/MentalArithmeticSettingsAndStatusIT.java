package com.marvin;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/** Gespeicherte Einstellungen (#312) und Endstatus eines Trainings (#313) im Modul mental-arithmetic. */
class MentalArithmeticSettingsAndStatusIT extends AbstractIntegrationTest {

    private static final String BASE = "/mental_arithmetic";

    @BeforeEach
    void cleanDatabase() {
        truncateDataTables();
    }

    @Test
    void savedSettingsStayCurrentAndTrainingsKeepTheirOwn() {
        final String firstId = createSession("training-a", null).get("id").asText();
        final String secondId = createSession("training-b", null).get("id").asText();

        get("/settings");
        saveSettings("saved-1");
        createSession("training-c", null);
        saveSettings("saved-2");

        assertThat(get("/settings").get("sessionName").asText()).isEqualTo("saved-2");
        assertThat(get("/settings").get("operations")).hasSize(1);
        assertThat(get("/sessions/" + firstId).get("settings").get("sessionName").asText()).isEqualTo("training-a");
        assertThat(get("/sessions/" + secondId).get("settings").get("sessionName").asText()).isEqualTo("training-b");
    }

    @Test
    void firstSaveWithoutAnySettingsCreatesCurrentSettings() {
        createSession("training-a", null);

        saveSettings("first-save");

        assertThat(get("/settings").get("sessionName").asText()).isEqualTo("first-save");
    }

    @Test
    void cancelledTrainingStaysCancelled() {
        final String id = startedSession(null);
        final ObjectNode session = (ObjectNode) get("/sessions/" + id);
        session.put("status", "CANCELLED");

        final JsonNode updated = update(id, session);
        post("/sessions/" + id + "/pause");
        final JsonNode completed = post("/sessions/" + id + "/complete");

        assertThat(updated.get("status").asText()).isEqualTo("CANCELLED");
        assertThat(completed.get("status").asText()).isEqualTo("CANCELLED");
        assertThat(completed.get("isCompleted").asBoolean()).isFalse();
        assertThat(storedStatus(id)).isEqualTo("CANCELLED");
    }

    @Test
    void completionAfterTheTimeLimitIsTimedOut() {
        final String id = startedSession(1);
        moveStartIntoPast(id, 61);

        final JsonNode completed = post("/sessions/" + id + "/complete");

        assertThat(completed.get("status").asText()).isEqualTo("TIMED_OUT");
        assertThat(completed.get("isTimedOut").asBoolean()).isTrue();
        assertThat(post("/sessions/" + id + "/complete").get("status").asText()).isEqualTo("TIMED_OUT");
        assertThat(storedStatus(id)).isEqualTo("TIMED_OUT");
    }

    @Test
    void completionWithinTheTimeLimitIsCompleted() {
        final String id = startedSession(1);
        moveStartIntoPast(id, 30);

        assertThat(post("/sessions/" + id + "/complete").get("status").asText()).isEqualTo("COMPLETED");
        assertThat(storedStatus(id)).isEqualTo("COMPLETED");
    }

    private String startedSession(final Integer timeLimitMinutes) {
        final String id = createSession("status", timeLimitMinutes).get("id").asText();
        post("/sessions/" + id + "/start");
        return id;
    }

    private void moveStartIntoPast(final String id, final int seconds) {
        jdbcTemplate.update("UPDATE mental_arithmetic.arithmetic_session SET start_time = start_time - make_interval(secs => ?) WHERE id = ?",
                seconds, id);
    }

    private String storedStatus(final String id) {
        return jdbcTemplate.queryForObject("SELECT status FROM mental_arithmetic.arithmetic_session WHERE id = ?", String.class, id);
    }

    private static String settings(final String name, final Integer timeLimit) {
        return """
                {"operations": ["ADDITION"], "difficulty": "EASY", "problemCount": 3, "timeLimit": %s,
                 "showImmediateFeedback": true, "allowPause": true, "showProgress": true, "showTimer": true,
                 "enableSound": false, "useKeypad": false, "sessionName": "%s", "shuffleProblems": false,
                 "repeatIncorrectProblems": false, "maxRetries": 1, "showCorrectAnswer": true}
                """.formatted(timeLimit, name);
    }

    private JsonNode createSession(final String name, final Integer timeLimit) {
        return parseJson(webTestClient.post().uri(BASE + "/sessions")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(settings(name, timeLimit))
                .exchange()
                .expectStatus().isCreated()
                .expectBody(String.class).returnResult().getResponseBody());
    }

    private void saveSettings(final String name) {
        webTestClient.put().uri(BASE + "/settings")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(settings(name, null))
                .exchange()
                .expectStatus().isOk();
    }

    private JsonNode update(final String id, final JsonNode session) {
        return parseJson(webTestClient.put().uri(BASE + "/sessions/" + id)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(session.toString())
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class).returnResult().getResponseBody());
    }

    private JsonNode get(final String path) {
        return parseJson(webTestClient.get().uri(BASE + path).exchange()
                .expectStatus().isOk()
                .expectBody(String.class).returnResult().getResponseBody());
    }

    private JsonNode post(final String path) {
        return parseJson(webTestClient.post().uri(BASE + path).exchange()
                .expectStatus().isOk()
                .expectBody(String.class).returnResult().getResponseBody());
    }
}
