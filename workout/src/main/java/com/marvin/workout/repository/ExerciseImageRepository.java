package com.marvin.workout.repository;

import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Reads and writes exercise images. Images are immutable once stored. */
@Repository("workoutExerciseImageRepository")
public class ExerciseImageRepository {

    private static final String CONTENT_TYPE = "image/jpeg";

    private final JdbcClient jdbc;

    /**
     * Creates the repository.
     *
     * @param jdbc the JDBC client
     */
    public ExerciseImageRepository(final JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Stores an image. An already existing image with the same id is kept unchanged.
     *
     * @param id      the image id
     * @param content the JPEG bytes
     */
    public void save(final UUID id, final byte[] content) {
        jdbc.sql("INSERT INTO workout.exercise_image (id, content, content_type) VALUES (?, ?, ?) ON CONFLICT (id) DO NOTHING")
                .params(id, content, CONTENT_TYPE)
                .update();
    }

    /**
     * Looks up an image.
     *
     * @param id the image id
     * @return the image bytes, or empty if unknown
     */
    public Optional<byte[]> find(final UUID id) {
        return jdbc.sql("SELECT content FROM workout.exercise_image WHERE id = ?")
                .param(id)
                .query((resultSet, rowNumber) -> resultSet.getBytes("content"))
                .optional();
    }
}
