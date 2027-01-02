package com.marvin.workout.repository;

import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Assigns and reads the revisions shared by exercises, plans and workouts. */
@Repository("workoutRevisionRepository")
public class RevisionRepository {

    private final JdbcClient jdbc;

    /**
     * Creates the repository.
     *
     * @param jdbc the JDBC client
     */
    public RevisionRepository(final JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Takes the database-wide synchronisation lock until the current transaction ends. */
    public void lock() {
        jdbc.sql("SELECT pg_advisory_xact_lock(hashtext('workout.sync'))").query(resultSet -> { });
    }

    /**
     * Draws the next revision. Call only while holding the lock.
     *
     * @return the revision
     */
    public long next() {
        return jdbc.sql("SELECT nextval('workout.revision_seq')").query(Long.class).single();
    }

    /**
     * Returns the highest revision of all stored records.
     *
     * @return the revision, or {@code 0} if there are no records
     */
    public long highest() {
        return jdbc.sql("SELECT GREATEST((SELECT max(revision) FROM workout.exercise), (SELECT max(revision) FROM workout.plan), "
                        + "(SELECT max(revision) FROM workout.workout), 0)")
                .query(Long.class)
                .single();
    }

    /**
     * Finds the records changed after a revision.
     *
     * @param cursor the revision to start after
     * @param limit  the maximum number of rows
     * @return the rows, ordered by revision
     */
    public List<RevisionRow> findAfter(final long cursor, final int limit) {
        return jdbc.sql("SELECT 'EXERCISE' AS type, id, revision FROM workout.exercise WHERE revision > :cursor "
                        + "UNION ALL SELECT 'PLAN', id, revision FROM workout.plan WHERE revision > :cursor "
                        + "UNION ALL SELECT 'WORKOUT', id, revision FROM workout.workout WHERE revision > :cursor "
                        + "ORDER BY revision LIMIT :limit")
                .param("cursor", cursor)
                .param("limit", limit)
                .query((resultSet, rowNumber) -> new RevisionRow(
                        RecordType.valueOf(resultSet.getString("type")), resultSet.getObject("id", UUID.class), resultSet.getLong("revision")))
                .list();
    }

    /** The kinds of synchronised records. */
    public enum RecordType {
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
    public record RevisionRow(RecordType type, UUID id, long revision) {
    }
}
