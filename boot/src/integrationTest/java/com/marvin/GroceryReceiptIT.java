package com.marvin;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.web.reactive.function.BodyInserters;

/** Laedt einen Kassenbon hoch; die OCR-Antwort liefert der Anthropic-Stub in WireMock (grocery). */
class GroceryReceiptIT extends AbstractIntegrationTest {

    private static final byte[] FAKE_JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16, 'J', 'F', 'I', 'F'};

    @BeforeEach
    void prepare() {
        truncateDataTables();
        resetWireMockJournal();
    }

    @Test
    void receiptUploadIsParsedFromAnthropicStubResponse() {
        final MultipartBodyBuilder body = new MultipartBodyBuilder();
        body.part("file", new ByteArrayResource(FAKE_JPEG) {
            @Override
            public String getFilename() {
                return "receipt.jpg";
            }
        }).contentType(MediaType.IMAGE_JPEG);

        final String location = webTestClient.post().uri("/receipts")
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(BodyInserters.fromMultipartData(body.build()))
                .exchange()
                .expectStatus().isCreated()
                .returnResult(Void.class)
                .getResponseHeaders().getFirst(HttpHeaders.LOCATION);

        assertThat(wireMockRequests("/v1/messages")).hasSize(1);
        assertThat(wireMockRequests("/v1/messages").get(0).get("body").asText()).contains("German grocery receipt");

        final JsonNode items = parseJson(webTestClient.get().uri(location + "/items").exchange()
                .expectStatus().isOk()
                .expectBody(String.class).returnResult().getResponseBody());
        assertThat(items).hasSize(2);
        assertThat(items.get(0).get("name").asText()).isEqualTo("Bio Vollmilch 1L");
        assertThat(items.get(0).get("quantity").asInt()).isEqualTo(2);
        assertThat(items.get(0).get("price").decimalValue()).isEqualByComparingTo("2.38");
    }

    @Test
    void llmMatchingRunAsksAnthropicStub() {
        webTestClient.post().uri("/articles/matching/llm-run").exchange().expectStatus().isOk();
    }
}
