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
 * A performed workout.
 *
 * @param id         the workout id
 * @param planId     the id of the plan followed, or {@code null}
 * @param planName   the name of the plan at the time of the workout
 * @param startedAt  when the workout was started
 * @param finishedAt when the workout was finished
 * @param exercises  the exercises in order
 * @param updatedAt  when the workout was last changed
 * @param deletedAt  when the workout was deleted, or {@code null}
 */
@JsonInclude(JsonInclude.Include.ALWAYS)
public record WorkoutDTO(
        @NotNull(message = "ID fehlt") UUID id,
        UUID planId,
        @NotNull(message = "Planname fehlt") @Size(min = 1, max = 120, message = "Planname muss 1 bis 120 Zeichen lang sein") String planName,
        @NotNull(message = "Startzeit fehlt") @PlausibleTimestamp Instant startedAt,
        @NotNull(message = "Endzeit fehlt") @PlausibleTimestamp Instant finishedAt,
        @NotNull(message = "Übungen fehlen") @Size(max = 50, message = "Höchstens 50 Übungen je Training erlaubt")
        List<@NotNull(message = "Übung fehlt") @Valid WorkoutExerciseDTO> exercises,
        @NotNull(message = "Änderungszeitpunkt fehlt") @PlausibleTimestamp Instant updatedAt,
        @PlausibleTimestamp Instant deletedAt) {
}
