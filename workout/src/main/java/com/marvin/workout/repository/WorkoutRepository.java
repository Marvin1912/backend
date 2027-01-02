package com.marvin.workout.repository;

import com.marvin.workout.dto.WorkoutDTO;
import com.marvin.workout.dto.WorkoutExerciseDTO;
import com.marvin.workout.dto.WorkoutSetDTO;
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

/** Reads and writes performed workouts with their exercises and sets. */
@Repository("workoutWorkoutRepository")
public class WorkoutRepository implements SyncRepository<WorkoutDTO> {

    private final JdbcClient jdbc;

    /**
     * Creates the repository.
     *
     * @param jdbc the JDBC client
     */
    public WorkoutRepository(final JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Instant> findUpdatedAt(final UUID id) {
        return jdbc.sql("SELECT updated_at FROM workout.workout WHERE id = ?")
                .param(id)
                .query((resultSet, rowNumber) -> Timestamps.fromColumn(resultSet, "updated_at"))
                .optional();
    }

    @Override
    public void upsert(final WorkoutDTO dto, final long revision) {
        jdbc.sql("INSERT INTO workout.workout (id, plan_id, plan_name, started_at, finished_at, updated_at, deleted_at, revision) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?) ON CONFLICT (id) DO UPDATE SET plan_id = EXCLUDED.plan_id, "
                        + "plan_name = EXCLUDED.plan_name, started_at = EXCLUDED.started_at, finished_at = EXCLUDED.finished_at, "
                        + "updated_at = EXCLUDED.updated_at, deleted_at = EXCLUDED.deleted_at, revision = EXCLUDED.revision")
                .params(dto.id(), dto.planId(), dto.planName(), Timestamps.toColumn(dto.startedAt()), Timestamps.toColumn(dto.finishedAt()),
                        Timestamps.toColumn(dto.updatedAt()), Timestamps.toColumn(dto.deletedAt()), revision)
                .update();
        jdbc.sql("DELETE FROM workout.workout_exercise WHERE workout_id = ?").param(dto.id()).update();
        for (int position = 0; position < dto.exercises().size(); position++) {
            insertExercise(dto.id(), position, dto.exercises().get(position));
        }
    }

    /**
     * Loads workouts.
     *
     * @param ids the workout ids
     * @return the known workouts, ordered by revision
     */
    public List<WorkoutDTO> findByIds(final Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        final Map<UUID, List<WorkoutExerciseDTO>> exercises = findExercises(ids);
        return jdbc.sql("SELECT id, plan_id, plan_name, started_at, finished_at, updated_at, deleted_at FROM workout.workout "
                        + "WHERE id IN (:ids) ORDER BY revision")
                .param("ids", ids)
                .query((resultSet, rowNumber) -> {
                    final UUID id = resultSet.getObject("id", UUID.class);
                    return new WorkoutDTO(
                            id,
                            resultSet.getObject("plan_id", UUID.class),
                            resultSet.getString("plan_name"),
                            Timestamps.fromColumn(resultSet, "started_at"),
                            Timestamps.fromColumn(resultSet, "finished_at"),
                            exercises.getOrDefault(id, List.of()),
                            Timestamps.fromColumn(resultSet, "updated_at"),
                            Timestamps.fromColumn(resultSet, "deleted_at"));
                })
                .list();
    }

    private void insertExercise(final UUID workoutId, final int position, final WorkoutExerciseDTO exercise) {
        jdbc.sql("INSERT INTO workout.workout_exercise (workout_id, position, exercise_id, exercise_name) VALUES (?, ?, ?, ?)")
                .params(workoutId, position, exercise.exerciseId(), exercise.exerciseName())
                .update();
        for (int setPosition = 0; setPosition < exercise.sets().size(); setPosition++) {
            final WorkoutSetDTO set = exercise.sets().get(setPosition);
            jdbc.sql("INSERT INTO workout.workout_set (workout_id, exercise_position, position, reps, weight_kg) VALUES (?, ?, ?, ?, ?)")
                    .params(workoutId, position, setPosition, set.reps(), set.weightKg())
                    .update();
        }
    }

    private Map<UUID, List<WorkoutExerciseDTO>> findExercises(final Collection<UUID> ids) {
        final Map<SetOwner, List<WorkoutSetDTO>> sets = findSets(ids);
        final Map<UUID, List<WorkoutExerciseDTO>> exercises = new HashMap<>();
        jdbc.sql("SELECT workout_id, position, exercise_id, exercise_name FROM workout.workout_exercise "
                        + "WHERE workout_id IN (:ids) ORDER BY workout_id, position")
                .param("ids", ids)
                .query(resultSet -> {
                    final UUID workoutId = resultSet.getObject("workout_id", UUID.class);
                    final SetOwner owner = new SetOwner(workoutId, resultSet.getInt("position"));
                    exercises.computeIfAbsent(workoutId, key -> new ArrayList<>()).add(new WorkoutExerciseDTO(
                            resultSet.getObject("exercise_id", UUID.class),
                            resultSet.getString("exercise_name"),
                            sets.getOrDefault(owner, List.of())));
                });
        return exercises;
    }

    private Map<SetOwner, List<WorkoutSetDTO>> findSets(final Collection<UUID> ids) {
        final Map<SetOwner, List<WorkoutSetDTO>> sets = new HashMap<>();
        jdbc.sql("SELECT workout_id, exercise_position, reps, weight_kg FROM workout.workout_set "
                        + "WHERE workout_id IN (:ids) ORDER BY workout_id, exercise_position, position")
                .param("ids", ids)
                .query(resultSet -> {
                    final SetOwner owner = new SetOwner(resultSet.getObject("workout_id", UUID.class), resultSet.getInt("exercise_position"));
                    sets.computeIfAbsent(owner, key -> new ArrayList<>())
                            .add(new WorkoutSetDTO(resultSet.getInt("reps"), resultSet.getBigDecimal("weight_kg")));
                });
        return sets;
    }
}
