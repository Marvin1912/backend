package com.marvin.workout.service;

import com.marvin.workout.dto.ExerciseDTO;
import com.marvin.workout.entity.ExerciseEntity;
import com.marvin.workout.mapper.WorkoutSyncMapper;
import com.marvin.workout.repository.ExerciseRepository;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Stores and loads exercises. */
@Component("workoutExerciseStore")
class ExerciseStore implements SyncStore<ExerciseDTO> {

    private final ExerciseRepository exercises;
    private final WorkoutSyncMapper mapper;

    ExerciseStore(final ExerciseRepository exercises, final WorkoutSyncMapper mapper) {
        this.exercises = exercises;
        this.mapper = mapper;
    }

    @Override
    public Optional<Instant> findUpdatedAt(final UUID id) {
        return exercises.findById(id).map(ExerciseEntity::getUpdatedAt);
    }

    @Override
    public void upsert(final ExerciseDTO dto, final long revision) {
        // The id comes from the client, so this merges: update if the row exists, insert otherwise. The lock excludes races.
        exercises.saveAndFlush(mapper.toEntity(dto, revision));
    }

    @Override
    public List<ExerciseDTO> findByIds(final Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return exercises.findAllByIdInOrderByRevision(ids).stream().map(mapper::toDTO).toList();
    }
}
