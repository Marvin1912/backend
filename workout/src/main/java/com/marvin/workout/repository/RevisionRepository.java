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
     * Finds the records changed after a revision.
     *
     * @param cursor the revision to start after
     * @param limit  the maximum number of rows
     * @return the rows, ordered by revision
     */
    public List<RevisionRow> findAfter(final long cursor, final int limit) {
        return jdbc.sql("SELECT 'exercise' AS type, id, revision FROM workout.exercise WHERE revision > :cursor "
                        + "UNION ALL SELECT 'plan', id, revision FROM workout.plan WHERE revision > :cursor "
                        + "UNION ALL SELECT 'workout', id, revision FROM workout.workout WHERE revision > :cursor "
                        + "ORDER BY revision LIMIT :limit")
                .param("cursor", cursor)
                .param("limit", limit)
                .query((resultSet, rowNumber) -> new RevisionRow(
                        resultSet.getString("type"), resultSet.getObject("id", UUID.class), resultSet.getLong("revision")))
                .list();
    }

    /**
     * A changed record.
     *
     * @param type     {@code exercise}, {@code plan} or {@code workout}
     * @param id       the record id
     * @param revision the revision of its last change
     */
    public record RevisionRow(String type, UUID id, long revision) {
    }
}
