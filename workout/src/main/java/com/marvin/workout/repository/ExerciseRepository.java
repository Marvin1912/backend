package com.marvin.workout.repository;

import com.marvin.workout.dto.ExerciseDTO;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Reads and writes exercises. */
@Repository("workoutExerciseRepository")
public class ExerciseRepository implements SyncRepository<ExerciseDTO> {

    private final JdbcClient jdbc;

    /**
     * Creates the repository.
     *
     * @param jdbc the JDBC client
     */
    public ExerciseRepository(final JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Instant> findUpdatedAt(final UUID id) {
        return jdbc.sql("SELECT updated_at FROM workout.exercise WHERE id = ?")
                .param(id)
                .query((resultSet, rowNumber) -> Timestamps.fromColumn(resultSet, "updated_at"))
                .optional();
    }

    @Override
    public void upsert(final ExerciseDTO dto, final long revision) {
        jdbc.sql("INSERT INTO workout.exercise (id, name, note, image_id, updated_at, deleted_at, revision) VALUES (?, ?, ?, ?, ?, ?, ?) "
                        + "ON CONFLICT (id) DO UPDATE SET name = EXCLUDED.name, note = EXCLUDED.note, image_id = EXCLUDED.image_id, "
                        + "updated_at = EXCLUDED.updated_at, deleted_at = EXCLUDED.deleted_at, revision = EXCLUDED.revision")
                .params(dto.id(), dto.name(), dto.note(), dto.imageId(), Timestamps.toColumn(dto.updatedAt()),
                        Timestamps.toColumn(dto.deletedAt()), revision)
                .update();
    }

    /**
     * Loads exercises.
     *
     * @param ids the exercise ids
     * @return the known exercises, ordered by revision
     */
    public List<ExerciseDTO> findByIds(final Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return jdbc.sql("SELECT id, name, note, image_id, updated_at, deleted_at FROM workout.exercise WHERE id IN (:ids) ORDER BY revision")
                .param("ids", ids)
                .query((resultSet, rowNumber) -> new ExerciseDTO(
                        resultSet.getObject("id", UUID.class),
                        resultSet.getString("name"),
                        resultSet.getString("note"),
                        resultSet.getObject("image_id", UUID.class),
                        Timestamps.fromColumn(resultSet, "updated_at"),
                        Timestamps.fromColumn(resultSet, "deleted_at")))
                .list();
    }
}
