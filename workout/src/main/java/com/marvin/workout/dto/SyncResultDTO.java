package com.marvin.workout.dto;

import java.util.UUID;

/**
 * Outcome of a single change.
 *
 * @param id     the id of the record, or {@code null} if the entry had none
 * @param status the outcome
 * @param reason why the change was rejected, or {@code null}
 */
public record SyncResultDTO(UUID id, SyncStatus status, String reason) {
}
