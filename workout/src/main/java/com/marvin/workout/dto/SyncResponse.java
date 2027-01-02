package com.marvin.workout.dto;

import java.util.List;

/**
 * A synchronisation response.
 *
 * @param cursor  the cursor to send next
 * @param hasMore whether further records are waiting
 * @param results the outcome of each sent change
 * @param changes the records newer than the requested cursor
 */
public record SyncResponse(long cursor, boolean hasMore, List<SyncResultDTO> results, SyncChangesDTO changes) {
}
