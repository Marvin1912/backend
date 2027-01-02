package com.marvin.workout.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.marvin.workout.dto.validation.PlausibleTimestamp;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

/**
 * An exercise.
 *
 * @param id        the exercise id
 * @param name      the name
 * @param note      an optional note
 * @param imageId   the optional image id
 * @param updatedAt when the exercise was last changed
 * @param deletedAt when the exercise was deleted, or {@code null}
 */
@JsonInclude(JsonInclude.Include.ALWAYS)
public record ExerciseDTO(
        @NotNull(message = "ID fehlt") UUID id,
        @NotNull(message = "Name fehlt") @Size(min = 1, max = 120, message = "Name muss 1 bis 120 Zeichen lang sein") String name,
        @Size(max = 1000, message = "Notiz darf höchstens 1000 Zeichen lang sein") String note,
        UUID imageId,
        @NotNull(message = "Änderungszeitpunkt fehlt") @PlausibleTimestamp Instant updatedAt,
        @PlausibleTimestamp Instant deletedAt) {
}
