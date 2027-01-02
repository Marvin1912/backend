package com.marvin.workout.repository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Access to one type of synchronised record.
 *
 * @param <T> the record type
 */
public interface SyncRepository<T> {

    /**
     * Looks up when a record was last changed.
     *
     * @param id the record id
     * @return the timestamp, or empty if unknown
     */
    Optional<Instant> findUpdatedAt(UUID id);

    /**
     * Inserts or replaces a record including all of its children. Must run within a transaction.
     *
     * @param dto      the record
     * @param revision the revision of this change
     */
    void upsert(T dto, long revision);
}
