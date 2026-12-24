package com.marvin;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Uebersetzt ein Wort ueber den DeepL-Stub in WireMock (vocabulary). */
class VocabularyTranslationIT extends AbstractIntegrationTest {

    @BeforeEach
    void prepare() {
        resetWireMockJournal();
    }

    @Test
    void translationComesFromDeepLStub() {
        webTestClient.get().uri(uri -> uri.path("/vocabulary/flashcards/translations").queryParam("word", "dog").queryParam("context", "animal").build())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$[0].text").isEqualTo("Hund");

        assertThat(wireMockRequests("/v2/translate")).hasSize(1);
        assertThat(wireMockRequests("/v2/translate").get(0).get("headers").get("Authorization").asText()).isEqualTo("DeepL-Auth-Key it-dummy-key");
    }
}
