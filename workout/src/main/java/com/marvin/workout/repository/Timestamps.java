package com.marvin.workout.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;

/** Converts between instants and {@code TIMESTAMPTZ} columns. */
final class Timestamps {

    private Timestamps() {
    }

    /**
     * Converts an instant, truncated to microseconds as PostgreSQL would otherwise round.
     *
     * @param instant the instant, may be {@code null}
     * @return the column value
     */
    static OffsetDateTime toColumn(final Instant instant) {
        return instant == null ? null : OffsetDateTime.ofInstant(instant.truncatedTo(ChronoUnit.MICROS), ZoneOffset.UTC);
    }

    static Instant fromColumn(final ResultSet resultSet, final String column) throws SQLException {
        final OffsetDateTime value = resultSet.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }
}
