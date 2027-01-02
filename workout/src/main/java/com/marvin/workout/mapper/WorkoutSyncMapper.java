package com.marvin.workout.mapper;

import com.marvin.workout.dto.ExerciseDTO;
import com.marvin.workout.dto.PlanDTO;
import com.marvin.workout.dto.PlanExerciseDTO;
import com.marvin.workout.dto.PlanSetDTO;
import com.marvin.workout.dto.WorkoutDTO;
import com.marvin.workout.dto.WorkoutExerciseDTO;
import com.marvin.workout.dto.WorkoutSetDTO;
import com.marvin.workout.entity.ExerciseEntity;
import com.marvin.workout.entity.PlanEntity;
import com.marvin.workout.entity.PlanExerciseEntity;
import com.marvin.workout.entity.PlanExerciseId;
import com.marvin.workout.entity.PlanSetEntity;
import com.marvin.workout.entity.PlanSetId;
import com.marvin.workout.entity.WorkoutEntity;
import com.marvin.workout.entity.WorkoutExerciseEntity;
import com.marvin.workout.entity.WorkoutExerciseId;
import com.marvin.workout.entity.WorkoutSetEntity;
import com.marvin.workout.entity.WorkoutSetId;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/** MapStruct mapper converting between the synchronised records and their entities. */
@Mapper(componentModel = "spring")
public interface WorkoutSyncMapper {

    /**
     * Maps an exercise to its entity.
     *
     * @param exercise the exercise
     * @param revision the revision of this change
     * @return the entity
     */
    ExerciseEntity toEntity(ExerciseDTO exercise, long revision);

    /**
     * Maps a plan without its exercises to its entity.
     *
     * @param plan     the plan
     * @param revision the revision of this change
     * @return the entity
     */
    PlanEntity toEntity(PlanDTO plan, long revision);

    /**
     * Maps a workout without its exercises to its entity.
     *
     * @param workout  the workout
     * @param revision the revision of this change
     * @return the entity
     */
    WorkoutEntity toEntity(WorkoutDTO workout, long revision);

    /**
     * Maps an exercise of a plan without its sets to its entity.
     *
     * @param key      the key
     * @param exercise the exercise
     * @return the entity
     */
    @Mapping(target = "id", source = "key")
    PlanExerciseEntity toEntity(PlanExerciseId key, PlanExerciseDTO exercise);

    /**
     * Maps a set of a plan to its entity.
     *
     * @param key the key
     * @param set the set
     * @return the entity
     */
    @Mapping(target = "id", source = "key")
    PlanSetEntity toEntity(PlanSetId key, PlanSetDTO set);

    /**
     * Maps an exercise of a workout without its sets to its entity.
     *
     * @param key      the key
     * @param exercise the exercise
     * @return the entity
     */
    @Mapping(target = "id", source = "key")
    WorkoutExerciseEntity toEntity(WorkoutExerciseId key, WorkoutExerciseDTO exercise);

    /**
     * Maps a set of a workout to its entity.
     *
     * @param key the key
     * @param set the set
     * @return the entity
     */
    @Mapping(target = "id", source = "key")
    WorkoutSetEntity toEntity(WorkoutSetId key, WorkoutSetDTO set);

    /**
     * Maps an exercise entity to its DTO.
     *
     * @param entity the entity
     * @return the exercise
     */
    ExerciseDTO toDTO(ExerciseEntity entity);

    /**
     * Maps a plan entity to its DTO.
     *
     * @param entity    the entity
     * @param exercises the already mapped exercises in order
     * @return the plan
     */
    @Mapping(target = "exercises", source = "exercises")
    PlanDTO toDTO(PlanEntity entity, List<PlanExerciseDTO> exercises);

    /**
     * Maps a plan exercise entity to its DTO.
     *
     * @param entity the entity
     * @param sets   the already mapped sets in order
     * @return the exercise
     */
    @Mapping(target = "sets", source = "sets")
    PlanExerciseDTO toDTO(PlanExerciseEntity entity, List<PlanSetDTO> sets);

    /**
     * Maps a workout entity to its DTO.
     *
     * @param entity    the entity
     * @param exercises the already mapped exercises in order
     * @return the workout
     */
    @Mapping(target = "exercises", source = "exercises")
    WorkoutDTO toDTO(WorkoutEntity entity, List<WorkoutExerciseDTO> exercises);

    /**
     * Maps a workout exercise entity to its DTO.
     *
     * @param entity the entity
     * @param sets   the already mapped sets in order
     * @return the exercise
     */
    @Mapping(target = "sets", source = "sets")
    WorkoutExerciseDTO toDTO(WorkoutExerciseEntity entity, List<WorkoutSetDTO> sets);

    /**
     * Maps a plan set entity to its DTO.
     *
     * @param entity the entity
     * @return the set
     */
    PlanSetDTO toDTO(PlanSetEntity entity);

    /**
     * Maps a workout set entity to its DTO.
     *
     * @param entity the entity
     * @return the set
     */
    WorkoutSetDTO toDTO(WorkoutSetEntity entity);

    /**
     * Truncates an instant to the microseconds kept by the database, which would otherwise round.
     *
     * @param instant the instant, may be {@code null}
     * @return the truncated instant
     */
    default Instant toMicroseconds(final Instant instant) {
        return instant == null ? null : instant.truncatedTo(ChronoUnit.MICROS);
    }
}
