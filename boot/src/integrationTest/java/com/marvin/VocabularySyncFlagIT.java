package com.marvin;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/** Die Rueckmeldung des Anki-Syncs fuer eine Karte laesst die Gegenkarte weiter auf den Sync warten (#323). */
class VocabularySyncFlagIT extends AbstractIntegrationTest {

    private static final String CARDS = "/vocabulary/flashcards";

    @BeforeEach
    void cleanDatabase() {
        truncateDataTables();
    }

    @Test
    void syncReportOnlyClearsTheReportedCard() {
        webTestClient.post().uri("/vocabulary/decks").contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"name\": \"it-deck\"}")
                .exchange().expectStatus().isCreated();
        final int deckId = jdbcTemplate.queryForObject("SELECT id FROM vocabulary.deck WHERE name = 'it-deck'", Integer.class);
        webTestClient.post().uri(CARDS).contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"deckId\": %d, \"front\": \"tree\", \"back\": \"Baum\", \"updated\": true}".formatted(deckId))
                .exchange().expectStatus().isCreated();
        final ObjectNode card = (ObjectNode) pending().get(0);
        assertThat(pending()).hasSize(2);

        card.put("ankiId", "guid-1").put("updated", false);
        put(card);

        final JsonNode pending = pending();
        assertThat(pending).hasSize(1);
        assertThat(pending.get(0).get("id").asInt()).isNotEqualTo(card.get("id").asInt());
        assertThat(pending.get(0).path("ankiId").asText("")).isNotEqualTo("guid-1");

        card.put("back", "der Baum").put("updated", true);
        put(card);

        assertThat(pending()).hasSize(2);
    }

    private void put(final JsonNode card) {
        webTestClient.put().uri(CARDS).contentType(MediaType.APPLICATION_JSON).bodyValue(card.toString())
                .exchange().expectStatus().isNoContent();
    }

    private JsonNode pending() {
        return parseJson(webTestClient.get().uri(CARDS + "?updated=true").exchange()
                .expectStatus().isOk()
                .expectBody(String.class).returnResult().getResponseBody());
    }
}
