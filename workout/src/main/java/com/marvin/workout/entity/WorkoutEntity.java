package com.marvin.workout.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcType;
import org.hibernate.type.descriptor.jdbc.TimestampUtcAsOffsetDateTimeJdbcType;

/**
 * JPA entity representing a performed workout; its exercises are {@link WorkoutExerciseEntity}.
 *
 * <p>Timestamps are bound as {@code OffsetDateTime}: Hibernate's default for PostgreSQL goes through {@code java.sql.Timestamp}, which
 * shifts dates before 1582 and lets far future ones overflow into wrong but valid dates.</p>
 */
@Getter
@Setter
@Entity(name = "WorkoutModuleWorkout")
@Table(name = "workout", schema = "workout")
public class WorkoutEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "plan_id")
    private UUID planId;

    @Column(name = "plan_name", nullable = false, length = 120)
    private String planName;

    @Column(name = "started_at", nullable = false)
    @JdbcType(TimestampUtcAsOffsetDateTimeJdbcType.class)
    private Instant startedAt;

    @Column(name = "finished_at", nullable = false)
    @JdbcType(TimestampUtcAsOffsetDateTimeJdbcType.class)
    private Instant finishedAt;

    @Column(name = "updated_at", nullable = false)
    @JdbcType(TimestampUtcAsOffsetDateTimeJdbcType.class)
    private Instant updatedAt;

    @Column(name = "deleted_at")
    @JdbcType(TimestampUtcAsOffsetDateTimeJdbcType.class)
    private Instant deletedAt;

    @Column(name = "revision", nullable = false)
    private long revision;

    @Override
    public boolean equals(final Object o) {
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        final WorkoutEntity that = (WorkoutEntity) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }
}
