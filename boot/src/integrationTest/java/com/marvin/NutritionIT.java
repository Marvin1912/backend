package com.marvin;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.web.reactive.function.BodyInserters;

/** Mahlzeitenschaetzung (Text und Foto), Etiketten-Scan und Barcode-Suche gegen die WireMock-Stubs (nutrition). */
class NutritionIT extends AbstractIntegrationTest {

    private static final byte[] FAKE_JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16, 'J', 'F', 'I', 'F'};

    @BeforeEach
    void prepare() {
        resetWireMockJournal();
    }

    @Test
    void textMealEstimateUsesAnthropicStub() {
        webTestClient.post().uri("/nutrition/estimate")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{\"description\": \"Schnitzel mit Pommes\", \"portionHint\": \"eine Portion\"}")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.kcal").isEqualTo(650)
                .jsonPath("$.proteinG").isEqualTo(45)
                .jsonPath("$.assumptions").isEqualTo("Standard canteen portion of 400 g");

        assertThat(wireMockRequests("/v1/messages")).hasSize(1);
        assertThat(wireMockRequests("/v1/messages").get(0).get("body").asText()).contains("Schnitzel mit Pommes");
    }

    @Test
    void photoMealEstimateUsesAnthropicStub() {
        webTestClient.post().uri("/nutrition/estimate/photo")
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(BodyInserters.fromMultipartData(imagePart().build()))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.kcal").isEqualTo(640);
    }

    @Test
    void labelScanUsesAnthropicStub() {
        webTestClient.post().uri("/nutrition/foods/scan-label")
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(BodyInserters.fromMultipartData(imagePart().build()))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.name").isEqualTo("Haferflocken")
                .jsonPath("$.kcalPer100").isEqualTo(372);
    }

    @Test
    void barcodeLookupUsesOpenFoodFactsStub() {
        webTestClient.get().uri("/nutrition/foods/barcode/4001234567890").exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.name").isEqualTo("Haferflocken Zart")
                .jsonPath("$.brand").isEqualTo("Testmarke")
                .jsonPath("$.kcalPer100").isEqualTo(372);

        assertThat(wireMockRequests("/api/v2/product/4001234567890.json")).hasSize(1);
    }

    private static MultipartBodyBuilder imagePart() {
        final MultipartBodyBuilder body = new MultipartBodyBuilder();
        body.part("file", new ByteArrayResource(FAKE_JPEG) {
            @Override
            public String getFilename() {
                return "photo.jpg";
            }
        }).contentType(MediaType.IMAGE_JPEG);
        return body;
    }
}
