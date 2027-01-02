package com.marvin.workout.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.Objects;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.Immutable;

/** JPA entity representing a set of a {@link WorkoutExerciseEntity}. */
@Getter
@Setter
@Entity(name = "WorkoutModuleWorkoutSet")
@Immutable
@Table(name = "workout_set", schema = "workout")
public class WorkoutSetEntity extends ChildEntity<WorkoutSetId> {

    @EmbeddedId
    private WorkoutSetId id;

    @Column(name = "reps", nullable = false)
    private Integer reps;

    @Column(name = "weight_kg", precision = 6, scale = 2)
    private BigDecimal weightKg;

    @Override
    public boolean equals(final Object o) {
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        final WorkoutSetEntity that = (WorkoutSetEntity) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }
}
