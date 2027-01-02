package com.marvin.workout.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/**
 * An exercise within a performed workout.
 *
 * @param exerciseId   the exercise id
 * @param exerciseName the name of the exercise at the time of the workout
 * @param sets         the performed sets in order
 */
@JsonInclude(JsonInclude.Include.ALWAYS)
public record WorkoutExerciseDTO(
        @NotNull(message = "Übungs-ID fehlt") UUID exerciseId,
        @NotNull(message = "Übungsname fehlt") @Size(min = 1, max = 120, message = "Übungsname muss 1 bis 120 Zeichen lang sein")
        String exerciseName,
        @NotNull(message = "Sätze fehlen") @Size(max = 50, message = "Höchstens 50 Sätze je Übung erlaubt")
        List<@NotNull(message = "Satz fehlt") @Valid WorkoutSetDTO> sets) {
}
