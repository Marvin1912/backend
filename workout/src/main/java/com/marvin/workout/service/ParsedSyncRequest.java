package com.marvin.workout.service;

import com.marvin.workout.dto.SyncRequest;
import com.marvin.workout.dto.SyncResponse;
import com.marvin.workout.dto.SyncResultDTO;
import java.util.ArrayList;
import java.util.List;
import java.util.SortedMap;

/**
 * A request split into the entries that can be stored and those that could not be read.
 *
 * @param readable   the request without the unreadable entries
 * @param unreadable the outcome of each unreadable entry by its position among all sent entries
 */
public record ParsedSyncRequest(SyncRequest readable, SortedMap<Integer, SyncResultDTO> unreadable) {

    /**
     * Adds the outcomes of the unreadable entries to the response for the readable ones.
     *
     * @param response the response for {@link #readable()}
     * @return the response with one outcome per sent entry, in the order they were sent
     */
    public SyncResponse complete(final SyncResponse response) {
        final List<SyncResultDTO> results = new ArrayList<>(response.results());
        // Ascending order: every earlier entry is already in place, so the position is the final index.
        unreadable.forEach(results::add);
        return new SyncResponse(response.cursor(), response.hasMore(), results, response.changes());
    }
}
