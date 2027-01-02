package com.marvin.workout.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.Objects;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.Immutable;

/** JPA entity representing an exercise image, which never changes once stored. */
@Getter
@Setter
@Entity(name = "WorkoutModuleExerciseImage")
@Immutable
@Table(name = "exercise_image", schema = "workout")
public class ExerciseImageEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    // Deliberately without @Lob: that would map to a PostgreSQL large object instead of BYTEA.
    @Column(name = "content", nullable = false)
    private byte[] content;

    @Column(name = "content_type", nullable = false, length = 100)
    private String contentType;

    @Override
    public boolean equals(final Object o) {
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        final ExerciseImageEntity that = (ExerciseImageEntity) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }
}
