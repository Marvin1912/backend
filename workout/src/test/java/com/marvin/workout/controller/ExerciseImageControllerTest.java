package com.marvin.workout.controller;

import static org.assertj.core.api.Assertions.assertThat;

import com.marvin.workout.AbstractWorkoutDatabaseTest;
import java.util.Arrays;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

/** Tests for storing and reading exercise images. */
class ExerciseImageControllerTest extends AbstractWorkoutDatabaseTest {

    private static final String IMAGE_URI = "/workout/images/{id}";

    @Test
    void storesAndReturnsImage() {
        final UUID id = UUID.randomUUID();
        final byte[] content = jpeg(1000);

        put(id, content).expectStatus().isNoContent();

        client.get().uri(IMAGE_URI, id).exchange()
                .expectStatus().isOk()
                .expectHeader().contentType(MediaType.IMAGE_JPEG)
                .expectHeader().value(HttpHeaders.CACHE_CONTROL, value -> assertThat(value).contains("immutable"))
                .expectBody(byte[].class).isEqualTo(content);
    }

    @Test
    void acceptsImageAboveDefaultCodecLimit() {
        final UUID id = UUID.randomUUID();
        final byte[] content = jpeg(1_500_000);

        put(id, content).expectStatus().isNoContent();

        get(id).expectStatus().isOk().expectBody(byte[].class).isEqualTo(content);
    }

    @Test
    void repeatedPutKeepsFirstContent() {
        final UUID id = UUID.randomUUID();
        final byte[] first = jpeg(1000);
        final byte[] second = jpeg(2000);

        put(id, first).expectStatus().isNoContent();
        put(id, second).expectStatus().isNoContent();

        get(id).expectStatus().isOk().expectBody(byte[].class).isEqualTo(first);
    }

    @Test
    void acceptsImageOfExactlyTwoMegabytes() {
        final UUID id = UUID.randomUUID();
        final byte[] content = jpeg(2 * 1024 * 1024);

        put(id, content).expectStatus().isNoContent();

        get(id).expectStatus().isOk().expectBody(byte[].class).isEqualTo(content);
    }

    @Test
    void rejectsTooLargeImage() {
        put(UUID.randomUUID(), jpeg(2 * 1024 * 1024 + 1)).expectStatus().isEqualTo(HttpStatus.PAYLOAD_TOO_LARGE);
    }

    @Test
    void rejectsNonJpegContent() {
        final byte[] png = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};

        put(UUID.randomUUID(), png).expectStatus().isBadRequest();
    }

    @Test
    void rejectsEmptyBody() {
        client.put().uri(IMAGE_URI, UUID.randomUUID()).contentType(MediaType.IMAGE_JPEG).exchange()
                .expectStatus().isBadRequest();
    }

    @Test
    void unknownImageIsNotFound() {
        get(UUID.randomUUID()).expectStatus().isNotFound();
    }

    private WebTestClient.ResponseSpec put(final UUID id, final byte[] content) {
        return client.put().uri(IMAGE_URI, id).contentType(MediaType.IMAGE_JPEG).bodyValue(content).exchange();
    }

    private WebTestClient.ResponseSpec get(final UUID id) {
        return client.get().uri(IMAGE_URI, id).exchange();
    }

    private static byte[] jpeg(final int size) {
        final byte[] content = new byte[size];
        Arrays.fill(content, (byte) size);
        content[0] = (byte) 0xFF;
        content[1] = (byte) 0xD8;
        content[2] = (byte) 0xFF;
        return content;
    }
}
