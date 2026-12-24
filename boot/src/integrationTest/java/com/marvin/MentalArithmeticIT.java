package com.marvin;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/** Erzeugt eine Kopfrechen-Session und liest sie wieder aus (mental-arithmetic). */
class MentalArithmeticIT extends AbstractIntegrationTest {

    @BeforeEach
    void cleanDatabase() {
        truncateDataTables();
    }

    @Test
    void createsAndReadsSession() {
        final String created = webTestClient.post().uri("/mental_arithmetic/sessions")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("""
                        {"operations": ["ADDITION", "MULTIPLICATION"], "difficulty": "EASY", "problemCount": 5,
                         "timeLimit": 300, "showImmediateFeedback": true, "allowPause": true, "showProgress": true,
                         "showTimer": true, "enableSound": false, "useKeypad": false, "sessionName": "IT",
                         "shuffleProblems": false, "repeatIncorrectProblems": false, "maxRetries": 1,
                         "showCorrectAnswer": true}
                        """)
                .exchange()
                .expectStatus().isCreated()
                .expectBody(String.class).returnResult().getResponseBody();
        final JsonNode session = parseJson(created);
        final String id = session.get("id").asText();
        assertThat(session.get("status").asText()).isEqualTo("CREATED");
        assertThat(session.get("problems")).hasSize(5);

        final JsonNode loaded = parseJson(webTestClient.get().uri("/mental_arithmetic/sessions/" + id).exchange()
                .expectStatus().isOk()
                .expectBody(String.class).returnResult().getResponseBody());
        assertThat(loaded.get("id").asText()).isEqualTo(id);
        assertThat(loaded.get("settings").get("sessionName").asText()).isEqualTo("IT");
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM mental_arithmetic.arithmetic_session", Integer.class)).isEqualTo(1);
    }
}
