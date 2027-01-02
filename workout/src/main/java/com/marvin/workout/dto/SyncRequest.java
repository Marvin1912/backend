package com.marvin.workout.dto;

import java.util.List;
import java.util.Objects;

/**
 * A synchronisation request.
 *
 * @param cursor  the cursor of the last response, {@code 0} initially
 * @param changes the records changed by the client
 */
public record SyncRequest(long cursor, SyncChangesDTO changes) {

    /** Replaces missing changes with empty ones. */
    public SyncRequest {
        changes = Objects.requireNonNullElseGet(changes, () -> new SyncChangesDTO(List.of(), List.of(), List.of()));
    }
}
