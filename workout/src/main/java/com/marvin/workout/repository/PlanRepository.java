package com.marvin.workout.repository;

import com.marvin.workout.dto.PlanDTO;
import com.marvin.workout.dto.PlanExerciseDTO;
import com.marvin.workout.dto.PlanSetDTO;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Reads and writes plans with their exercises and sets. */
@Repository("workoutPlanRepository")
public class PlanRepository implements SyncRepository<PlanDTO> {

    private final JdbcClient jdbc;

    /**
     * Creates the repository.
     *
     * @param jdbc the JDBC client
     */
    public PlanRepository(final JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Instant> findUpdatedAt(final UUID id) {
        return jdbc.sql("SELECT updated_at FROM workout.plan WHERE id = ?")
                .param(id)
                .query((resultSet, rowNumber) -> Timestamps.fromColumn(resultSet, "updated_at"))
                .optional();
    }

    @Override
    public void upsert(final PlanDTO dto, final long revision) {
        jdbc.sql("INSERT INTO workout.plan (id, name, position, updated_at, deleted_at, revision) VALUES (?, ?, ?, ?, ?, ?) "
                        + "ON CONFLICT (id) DO UPDATE SET name = EXCLUDED.name, position = EXCLUDED.position, "
                        + "updated_at = EXCLUDED.updated_at, deleted_at = EXCLUDED.deleted_at, revision = EXCLUDED.revision")
                .params(dto.id(), dto.name(), dto.position(), Timestamps.toColumn(dto.updatedAt()),
                        Timestamps.toColumn(dto.deletedAt()), revision)
                .update();
        jdbc.sql("DELETE FROM workout.plan_exercise WHERE plan_id = ?").param(dto.id()).update();
        for (int position = 0; position < dto.exercises().size(); position++) {
            insertExercise(dto.id(), position, dto.exercises().get(position));
        }
    }

    /**
     * Loads plans.
     *
     * @param ids the plan ids
     * @return the known plans, ordered by revision
     */
    public List<PlanDTO> findByIds(final Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        final Map<UUID, List<PlanExerciseDTO>> exercises = findExercises(ids);
        return jdbc.sql("SELECT id, name, position, updated_at, deleted_at FROM workout.plan WHERE id IN (:ids) ORDER BY revision")
                .param("ids", ids)
                .query((resultSet, rowNumber) -> {
                    final UUID id = resultSet.getObject("id", UUID.class);
                    return new PlanDTO(
                            id,
                            resultSet.getString("name"),
                            resultSet.getInt("position"),
                            exercises.getOrDefault(id, List.of()),
                            Timestamps.fromColumn(resultSet, "updated_at"),
                            Timestamps.fromColumn(resultSet, "deleted_at"));
                })
                .list();
    }

    private void insertExercise(final UUID planId, final int position, final PlanExerciseDTO exercise) {
        jdbc.sql("INSERT INTO workout.plan_exercise (plan_id, position, exercise_id) VALUES (?, ?, ?)")
                .params(planId, position, exercise.exerciseId())
                .update();
        for (int setPosition = 0; setPosition < exercise.sets().size(); setPosition++) {
            final PlanSetDTO set = exercise.sets().get(setPosition);
            jdbc.sql("INSERT INTO workout.plan_set (plan_id, exercise_position, position, target_reps, target_weight_kg) "
                            + "VALUES (?, ?, ?, ?, ?)")
                    .params(planId, position, setPosition, set.targetReps(), set.targetWeightKg())
                    .update();
        }
    }

    private Map<UUID, List<PlanExerciseDTO>> findExercises(final Collection<UUID> ids) {
        final Map<SetOwner, List<PlanSetDTO>> sets = findSets(ids);
        final Map<UUID, List<PlanExerciseDTO>> exercises = new HashMap<>();
        jdbc.sql("SELECT plan_id, position, exercise_id FROM workout.plan_exercise WHERE plan_id IN (:ids) ORDER BY plan_id, position")
                .param("ids", ids)
                .query(resultSet -> {
                    final UUID planId = resultSet.getObject("plan_id", UUID.class);
                    final SetOwner owner = new SetOwner(planId, resultSet.getInt("position"));
                    exercises.computeIfAbsent(planId, key -> new ArrayList<>()).add(new PlanExerciseDTO(
                            resultSet.getObject("exercise_id", UUID.class), sets.getOrDefault(owner, List.of())));
                });
        return exercises;
    }

    private Map<SetOwner, List<PlanSetDTO>> findSets(final Collection<UUID> ids) {
        final Map<SetOwner, List<PlanSetDTO>> sets = new HashMap<>();
        jdbc.sql("SELECT plan_id, exercise_position, target_reps, target_weight_kg FROM workout.plan_set "
                        + "WHERE plan_id IN (:ids) ORDER BY plan_id, exercise_position, position")
                .param("ids", ids)
                .query(resultSet -> {
                    final SetOwner owner = new SetOwner(resultSet.getObject("plan_id", UUID.class), resultSet.getInt("exercise_position"));
                    sets.computeIfAbsent(owner, key -> new ArrayList<>())
                            .add(new PlanSetDTO(resultSet.getInt("target_reps"), resultSet.getBigDecimal("target_weight_kg")));
                });
        return sets;
    }
}
