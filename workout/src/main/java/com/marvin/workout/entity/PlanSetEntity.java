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

/** JPA entity representing a set of a {@link PlanExerciseEntity}. */
@Getter
@Setter
@Entity(name = "WorkoutModulePlanSet")
@Immutable
@Table(name = "plan_set", schema = "workout")
public class PlanSetEntity extends ChildEntity<PlanSetId> {

    @EmbeddedId
    private PlanSetId id;

    @Column(name = "target_reps", nullable = false)
    private Integer targetReps;

    @Column(name = "target_weight_kg", precision = 6, scale = 2)
    private BigDecimal targetWeightKg;

    @Override
    public boolean equals(final Object o) {
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        final PlanSetEntity that = (PlanSetEntity) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }
}
