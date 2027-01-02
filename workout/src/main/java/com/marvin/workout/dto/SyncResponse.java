package com.marvin.workout.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/**
 * A synchronisation response.
 *
 * @param cursor  the cursor to send next
 * @param hasMore whether further records are waiting
 * @param results the outcome of each sent change
 * @param changes the records newer than the requested cursor
 */
@JsonInclude(JsonInclude.Include.ALWAYS)
public record SyncResponse(long cursor, boolean hasMore, List<SyncResultDTO> results, SyncChangesDTO changes) {
}
