package com.marvin.workout.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/**
 * An exercise within a plan.
 *
 * @param exerciseId the exercise id
 * @param sets       the planned sets in order
 */
@JsonInclude(JsonInclude.Include.ALWAYS)
public record PlanExerciseDTO(
        @NotNull(message = "Übungs-ID fehlt") UUID exerciseId,
        @NotNull(message = "Sätze fehlen") @Size(max = 50, message = "Höchstens 50 Sätze je Übung erlaubt")
        List<@NotNull(message = "Satz fehlt") @Valid PlanSetDTO> sets) {
}
