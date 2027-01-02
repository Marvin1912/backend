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
 * JPA entity representing an exercise.
 *
 * <p>Timestamps are bound as {@code OffsetDateTime}: Hibernate's default for PostgreSQL goes through {@code java.sql.Timestamp}, which
 * shifts dates before 1582 and lets far future ones overflow into wrong but valid dates.</p>
 */
@Getter
@Setter
@Entity(name = "WorkoutModuleExercise")
@Table(name = "exercise", schema = "workout")
public class ExerciseEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "name", nullable = false, length = 120)
    private String name;

    @Column(name = "note", length = 1000)
    private String note;

    @Column(name = "image_id")
    private UUID imageId;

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
        final ExerciseEntity that = (ExerciseEntity) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }
}
