package com.marvin.workout.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;
import java.util.Objects;

/**
 * Changed records of all types. Missing lists are empty; the lists may contain {@code null} elements sent by a client.
 *
 * @param exercises the exercises
 * @param plans     the plans
 * @param workouts  the workouts
 */
@JsonInclude(JsonInclude.Include.ALWAYS)
public record SyncChangesDTO(List<ExerciseDTO> exercises, List<PlanDTO> plans, List<WorkoutDTO> workouts) {

    /** Replaces missing lists with empty ones. */
    public SyncChangesDTO {
        exercises = Objects.requireNonNullElse(exercises, List.of());
        plans = Objects.requireNonNullElse(plans, List.of());
        workouts = Objects.requireNonNullElse(workouts, List.of());
    }
}
