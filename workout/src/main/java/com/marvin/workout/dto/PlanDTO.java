package com.marvin.workout.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.marvin.workout.dto.validation.PlausibleTimestamp;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * A training plan.
 *
 * @param id        the plan id
 * @param name      the name
 * @param position  the position within the list of plans
 * @param exercises the exercises in order
 * @param updatedAt when the plan was last changed
 * @param deletedAt when the plan was deleted, or {@code null}
 */
@JsonInclude(JsonInclude.Include.ALWAYS)
public record PlanDTO(
        @NotNull(message = "ID fehlt") UUID id,
        @NotNull(message = "Name fehlt") @Size(min = 1, max = 120, message = "Name muss 1 bis 120 Zeichen lang sein") String name,
        @NotNull(message = "Position fehlt") Integer position,
        @NotNull(message = "Übungen fehlen") @Size(max = 50, message = "Höchstens 50 Übungen je Plan erlaubt")
        List<@NotNull(message = "Übung fehlt") @Valid PlanExerciseDTO> exercises,
        @NotNull(message = "Änderungszeitpunkt fehlt") @PlausibleTimestamp Instant updatedAt,
        @PlausibleTimestamp Instant deletedAt) {
}
