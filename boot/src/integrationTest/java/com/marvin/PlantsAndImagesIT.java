package com.marvin;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Base64;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.web.reactive.function.BodyInserters;

/** Legt eine Pflanze mit Bild an und liest Pflanze und Bild ueber die REST-API wieder aus (plants + image-server). */
class PlantsAndImagesIT extends AbstractIntegrationTest {

    private static final byte[] PNG = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==");

    @BeforeEach
    void cleanDatabase() {
        truncateDataTables();
    }

    @Test
    void createsPlantWithImageAndReadsBothBack() {
        final MultipartBodyBuilder body = new MultipartBodyBuilder();
        body.part("plant", """
                {"name": "Monstera", "species": "Monstera deliciosa", "description": "Integrationstest",
                 "careInstructions": "hell, nicht zu nass", "location": "LIVING_ROOM", "wateringFrequency": 7,
                 "lastWateredDate": "2026-12-01", "fertilizingFrequency": 30, "lastFertilizedDate": "2026-12-01"}
                """, MediaType.APPLICATION_JSON);
        body.part("image", new ByteArrayResource(PNG) {
            @Override
            public String getFilename() {
                return "plant.png";
            }
        }).contentType(MediaType.IMAGE_PNG);

        final String location = webTestClient.post().uri(uri -> uri.path("/plants").queryParam("content-type", "image/png").build())
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(BodyInserters.fromMultipartData(body.build()))
                .exchange()
                .expectStatus().isCreated()
                .returnResult(Void.class)
                .getResponseHeaders().getFirst(HttpHeaders.LOCATION);
        assertThat(location).startsWith("/plants/");

        final String plantJson = webTestClient.get().uri(location).exchange()
                .expectStatus().isOk()
                .expectBody(String.class).returnResult().getResponseBody();
        final JsonNode plant = parseJson(plantJson);
        assertThat(plant.get("name").asText()).isEqualTo("Monstera");
        assertThat(plant.get("location").asText()).isEqualTo("LIVING_ROOM");
        assertThat(plant.get("wateringFrequency").asInt()).isEqualTo(7);

        final String imageUuid = plant.get("image").asText();
        assertThat(imageUuid).isNotBlank();
        final byte[] image = webTestClient.get().uri("/images/" + imageUuid).accept(MediaType.IMAGE_PNG).exchange()
                .expectStatus().isOk()
                .expectHeader().contentType(MediaType.IMAGE_PNG)
                .expectBody(byte[].class).returnResult().getResponseBody();
        assertThat(image).isEqualTo(PNG);
    }
}
