package com.marvin.workout.controller;

import static org.assertj.core.api.Assertions.assertThat;

import com.marvin.workout.AbstractWorkoutDatabaseTest;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;

/** Tests uploads of the same image that overlap, for example because a client repeats a request that timed out. */
class ExerciseImageConcurrencyTest extends AbstractWorkoutDatabaseTest {

    @Test
    void simultaneousUploadsOfOneImageBothSucceed() throws Exception {
        final UUID id = UUID.randomUUID();
        final byte[] first = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1};
        final byte[] second = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 2};
        // Delays every insert, so that both requests reach the database before either image is stored.
        jdbc.sql("CREATE OR REPLACE FUNCTION workout.test_delay_image() RETURNS trigger LANGUAGE plpgsql AS "
                + "'BEGIN PERFORM pg_sleep(0.5); RETURN NEW; END'").update();
        jdbc.sql("CREATE TRIGGER test_delay BEFORE INSERT ON workout.exercise_image FOR EACH ROW "
                + "EXECUTE FUNCTION workout.test_delay_image()").update();
        final ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            final List<Callable<HttpStatusCode>> uploads = List.of(() -> put(id, first), () -> put(id, second));
            for (final Future<HttpStatusCode> status : executor.invokeAll(uploads, 30, TimeUnit.SECONDS)) {
                assertThat(status.get().value()).isEqualTo(204);
            }

            assertThat(jdbc.sql("SELECT content FROM workout.exercise_image WHERE id = ?").param(id).query(byte[].class).list())
                    .singleElement().isIn(first, second);
        } finally {
            executor.shutdownNow();
            jdbc.sql("DROP TRIGGER test_delay ON workout.exercise_image").update();
            jdbc.sql("DROP FUNCTION workout.test_delay_image()").update();
        }
    }

    private HttpStatusCode put(final UUID id, final byte[] content) {
        return client.put().uri("/workout/images/{id}", id).contentType(MediaType.IMAGE_JPEG).bodyValue(content)
                .exchange().returnResult(Void.class).getStatus();
    }
}
