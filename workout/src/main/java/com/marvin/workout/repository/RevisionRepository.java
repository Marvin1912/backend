package com.marvin.workout.repository;

import com.marvin.workout.entity.ExerciseEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/**
 * Assigns and reads the revisions shared by exercises, plans and workouts.
 *
 * <p>All queries are native: they use PostgreSQL features or span the three tables. The entity type is only there because Spring Data
 * requires one.</p>
 */
@Repository("workoutRevisionRepository")
public interface RevisionRepository extends org.springframework.data.repository.Repository<ExerciseEntity, UUID> {

    /** Takes the database-wide synchronisation lock until the current transaction ends. */
    // The cast spares Hibernate the type void, for which it has no mapping.
    @Query(value = "SELECT CAST(pg_advisory_xact_lock(hashtext('workout.sync')) AS text)", nativeQuery = true)
    void lock();

    /**
     * Draws the next revision. Call only while holding the lock.
     *
     * @return the revision
     */
    @Query(value = "SELECT nextval('workout.revision_seq')", nativeQuery = true)
    long next();

    /**
     * Returns the highest revision of all stored records.
     *
     * @return the revision, or {@code 0} if there are no records
     */
    @Query(value = "SELECT GREATEST((SELECT max(revision) FROM workout.exercise), (SELECT max(revision) FROM workout.plan), "
            + "(SELECT max(revision) FROM workout.workout), 0)", nativeQuery = true)
    long highest();

    /**
     * Finds the records changed after a revision.
     *
     * @param cursor the revision to start after
     * @param limit  the maximum number of rows
     * @return the rows, ordered by revision
     */
    default List<RevisionRow> findAfter(final long cursor, final int limit) {
        return findColumnsAfter(cursor, limit).stream()
                .map(row -> new RevisionRow(RecordType.valueOf(row.getType()), row.getId(), row.getRevision()))
                .toList();
    }

    /**
     * Reads the columns for {@link #findAfter(long, int)}.
     *
     * @param cursor the revision to start after
     * @param limit  the maximum number of rows
     * @return the columns, ordered by revision
     */
    @Query(value = "SELECT 'EXERCISE' AS type, id, revision FROM workout.exercise WHERE revision > :cursor "
            + "UNION ALL SELECT 'PLAN', id, revision FROM workout.plan WHERE revision > :cursor "
            + "UNION ALL SELECT 'WORKOUT', id, revision FROM workout.workout WHERE revision > :cursor "
            + "ORDER BY revision LIMIT :limit", nativeQuery = true)
    List<RevisionColumns> findColumnsAfter(@Param("cursor") long cursor, @Param("limit") int limit);

    /** The kinds of synchronised records. */
    enum RecordType {
        /** An exercise. */
        EXERCISE,
        /** A training plan. */
        PLAN,
        /** A performed workout. */
        WORKOUT
    }

    /**
     * A changed record.
     *
     * @param type     the kind of record
     * @param id       the record id
     * @param revision the revision of its last change
     */
    record RevisionRow(RecordType type, UUID id, long revision) {
    }

    /** The columns of a {@link RevisionRow}. */
    interface RevisionColumns {

        /**
         * Returns the name of the {@link RecordType}.
         *
         * @return the name
         */
        String getType();

        /**
         * Returns the record id.
         *
         * @return the id
         */
        UUID getId();

        /**
         * Returns the revision of the last change.
         *
         * @return the revision
         */
        long getRevision();
    }
}
