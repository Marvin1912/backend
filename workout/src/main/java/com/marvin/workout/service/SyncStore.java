package com.marvin.workout.service;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Stores and loads one type of synchronised record as a whole. All methods must run within a transaction.
 *
 * @param <T> the record type
 */
interface SyncStore<T> {

    /**
     * Looks up when a record was last changed.
     *
     * @param id the record id
     * @return the timestamp, or empty if unknown
     */
    Optional<Instant> findUpdatedAt(UUID id);

    /**
     * Inserts or replaces a record including all of its children. Everything is written on return, so that database errors
     * surface here.
     *
     * @param dto      the record
     * @param revision the revision of this change
     */
    void upsert(T dto, long revision);

    /**
     * Loads records.
     *
     * @param ids the record ids
     * @return the known records, ordered by revision
     */
    List<T> findByIds(Collection<UUID> ids);
}
