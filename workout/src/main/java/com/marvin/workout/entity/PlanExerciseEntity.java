package com.marvin.workout.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.Objects;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.Immutable;

/** JPA entity representing an exercise within a {@link PlanEntity}. */
@Getter
@Setter
@Entity(name = "WorkoutModulePlanExercise")
@Immutable
@Table(name = "plan_exercise", schema = "workout")
public class PlanExerciseEntity extends ChildEntity<PlanExerciseId> {

    @EmbeddedId
    private PlanExerciseId id;

    @Column(name = "exercise_id", nullable = false)
    private UUID exerciseId;

    @Override
    public boolean equals(final Object o) {
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        final PlanExerciseEntity that = (PlanExerciseEntity) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }
}
