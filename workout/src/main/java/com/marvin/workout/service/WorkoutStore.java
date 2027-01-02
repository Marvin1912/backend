package com.marvin.workout.service;

import com.marvin.workout.dto.WorkoutDTO;
import com.marvin.workout.dto.WorkoutExerciseDTO;
import com.marvin.workout.dto.WorkoutSetDTO;
import com.marvin.workout.entity.WorkoutEntity;
import com.marvin.workout.entity.WorkoutExerciseEntity;
import com.marvin.workout.entity.WorkoutExerciseId;
import com.marvin.workout.entity.WorkoutSetEntity;
import com.marvin.workout.entity.WorkoutSetId;
import com.marvin.workout.mapper.WorkoutSyncMapper;
import com.marvin.workout.repository.WorkoutExerciseRepository;
import com.marvin.workout.repository.WorkoutRepository;
import com.marvin.workout.repository.WorkoutSetRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Stores and loads workouts with their exercises and sets. */
@Component("workoutWorkoutStore")
class WorkoutStore implements SyncStore<WorkoutDTO> {

    private final WorkoutRepository workouts;
    private final WorkoutExerciseRepository exercises;
    private final WorkoutSetRepository sets;
    private final WorkoutSyncMapper mapper;

    WorkoutStore(final WorkoutRepository workouts, final WorkoutExerciseRepository exercises, final WorkoutSetRepository sets,
            final WorkoutSyncMapper mapper) {
        this.workouts = workouts;
        this.exercises = exercises;
        this.sets = sets;
        this.mapper = mapper;
    }

    @Override
    public Optional<Instant> findUpdatedAt(final UUID id) {
        return workouts.findById(id).map(WorkoutEntity::getUpdatedAt);
    }

    @Override
    public void upsert(final WorkoutDTO dto, final long revision) {
        // The id comes from the client, so this merges: update if the row exists, insert otherwise. The lock excludes races.
        workouts.saveAndFlush(mapper.toEntity(dto, revision));
        // Hibernate would run inserts before deletes and hit the keys of the old rows. Hence the delete statement runs at once,
        // and each level is flushed before the next one refers to it.
        exercises.deleteAllByWorkoutId(dto.id());
        final List<WorkoutExerciseEntity> exerciseEntities = new ArrayList<>();
        final List<WorkoutSetEntity> setEntities = new ArrayList<>();
        for (int position = 0; position < dto.exercises().size(); position++) {
            final WorkoutExerciseDTO exercise = dto.exercises().get(position);
            exerciseEntities.add(mapper.toEntity(new WorkoutExerciseId(dto.id(), position), exercise));
            for (int setPosition = 0; setPosition < exercise.sets().size(); setPosition++) {
                setEntities.add(mapper.toEntity(new WorkoutSetId(dto.id(), position, setPosition), exercise.sets().get(setPosition)));
            }
        }
        exercises.saveAllAndFlush(exerciseEntities);
        sets.saveAllAndFlush(setEntities);
    }

    @Override
    public List<WorkoutDTO> findByIds(final Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        // One statement per table instead of one per workout and exercise.
        final Map<UUID, List<WorkoutExerciseDTO>> exercisesByWorkout = findExercises(ids);
        return workouts.findAllByIdInOrderByRevision(ids).stream()
                .map(workout -> mapper.toDTO(workout, exercisesByWorkout.getOrDefault(workout.getId(), List.of())))
                .toList();
    }

    private Map<UUID, List<WorkoutExerciseDTO>> findExercises(final Collection<UUID> ids) {
        final Map<WorkoutExerciseId, List<WorkoutSetDTO>> setsByExercise = findSets(ids);
        final Map<UUID, List<WorkoutExerciseDTO>> result = new HashMap<>();
        for (final WorkoutExerciseEntity exercise : exercises.findAllByWorkoutIds(ids)) {
            result.computeIfAbsent(exercise.getId().workoutId(), key -> new ArrayList<>())
                    .add(mapper.toDTO(exercise, setsByExercise.getOrDefault(exercise.getId(), List.of())));
        }
        return result;
    }

    private Map<WorkoutExerciseId, List<WorkoutSetDTO>> findSets(final Collection<UUID> ids) {
        final Map<WorkoutExerciseId, List<WorkoutSetDTO>> result = new HashMap<>();
        for (final WorkoutSetEntity set : sets.findAllByWorkoutIds(ids)) {
            final WorkoutSetId id = set.getId();
            result.computeIfAbsent(new WorkoutExerciseId(id.workoutId(), id.exercisePosition()), key -> new ArrayList<>())
                    .add(mapper.toDTO(set));
        }
        return result;
    }
}
