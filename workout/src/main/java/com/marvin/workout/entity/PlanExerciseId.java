package com.marvin.workout.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/**
 * Key of a {@link PlanExerciseEntity}.
 *
 * @param planId   the plan id
 * @param position the position of the exercise within the plan
 */
@Embeddable
public record PlanExerciseId(
        @Column(name = "plan_id", nullable = false) UUID planId,
        @Column(name = "position", nullable = false) int position) implements Serializable {
}
