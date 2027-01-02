package com.marvin.workout.service;

import com.marvin.workout.dto.PlanDTO;
import com.marvin.workout.dto.PlanExerciseDTO;
import com.marvin.workout.dto.PlanSetDTO;
import com.marvin.workout.entity.PlanEntity;
import com.marvin.workout.entity.PlanExerciseEntity;
import com.marvin.workout.entity.PlanExerciseId;
import com.marvin.workout.entity.PlanSetEntity;
import com.marvin.workout.entity.PlanSetId;
import com.marvin.workout.mapper.WorkoutSyncMapper;
import com.marvin.workout.repository.PlanExerciseRepository;
import com.marvin.workout.repository.PlanRepository;
import com.marvin.workout.repository.PlanSetRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Stores and loads plans with their exercises and sets. */
@Component("workoutPlanStore")
class PlanStore implements SyncStore<PlanDTO> {

    private final PlanRepository plans;
    private final PlanExerciseRepository exercises;
    private final PlanSetRepository sets;
    private final WorkoutSyncMapper mapper;

    PlanStore(final PlanRepository plans, final PlanExerciseRepository exercises, final PlanSetRepository sets,
            final WorkoutSyncMapper mapper) {
        this.plans = plans;
        this.exercises = exercises;
        this.sets = sets;
        this.mapper = mapper;
    }

    @Override
    public Optional<Instant> findUpdatedAt(final UUID id) {
        return plans.findById(id).map(PlanEntity::getUpdatedAt);
    }

    @Override
    public void upsert(final PlanDTO dto, final long revision) {
        // The id comes from the client, so this merges: update if the row exists, insert otherwise. The lock excludes races.
        plans.saveAndFlush(mapper.toEntity(dto, revision));
        // Hibernate would run inserts before deletes and hit the keys of the old rows. Hence the delete statement runs at once,
        // and each level is flushed before the next one refers to it.
        exercises.deleteAllByPlanId(dto.id());
        final List<PlanExerciseEntity> exerciseEntities = new ArrayList<>();
        final List<PlanSetEntity> setEntities = new ArrayList<>();
        for (int position = 0; position < dto.exercises().size(); position++) {
            final PlanExerciseDTO exercise = dto.exercises().get(position);
            exerciseEntities.add(mapper.toEntity(new PlanExerciseId(dto.id(), position), exercise));
            for (int setPosition = 0; setPosition < exercise.sets().size(); setPosition++) {
                setEntities.add(mapper.toEntity(new PlanSetId(dto.id(), position, setPosition), exercise.sets().get(setPosition)));
            }
        }
        exercises.saveAllAndFlush(exerciseEntities);
        sets.saveAllAndFlush(setEntities);
    }

    @Override
    public List<PlanDTO> findByIds(final Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        // One statement per table instead of one per plan and exercise.
        final Map<UUID, List<PlanExerciseDTO>> exercisesByPlan = findExercises(ids);
        return plans.findAllByIdInOrderByRevision(ids).stream()
                .map(plan -> mapper.toDTO(plan, exercisesByPlan.getOrDefault(plan.getId(), List.of())))
                .toList();
    }

    private Map<UUID, List<PlanExerciseDTO>> findExercises(final Collection<UUID> ids) {
        final Map<PlanExerciseId, List<PlanSetDTO>> setsByExercise = findSets(ids);
        final Map<UUID, List<PlanExerciseDTO>> result = new HashMap<>();
        for (final PlanExerciseEntity exercise : exercises.findAllByPlanIds(ids)) {
            result.computeIfAbsent(exercise.getId().planId(), key -> new ArrayList<>())
                    .add(mapper.toDTO(exercise, setsByExercise.getOrDefault(exercise.getId(), List.of())));
        }
        return result;
    }

    private Map<PlanExerciseId, List<PlanSetDTO>> findSets(final Collection<UUID> ids) {
        final Map<PlanExerciseId, List<PlanSetDTO>> result = new HashMap<>();
        for (final PlanSetEntity set : sets.findAllByPlanIds(ids)) {
            final PlanSetId id = set.getId();
            result.computeIfAbsent(new PlanExerciseId(id.planId(), id.exercisePosition()), key -> new ArrayList<>())
                    .add(mapper.toDTO(set));
        }
        return result;
    }
}
