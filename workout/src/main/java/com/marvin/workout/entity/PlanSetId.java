package com.marvin.workout.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/**
 * Key of a {@link PlanSetEntity}.
 *
 * @param planId           the plan id
 * @param exercisePosition the position of the exercise within the plan
 * @param position         the position of the set within the exercise
 */
@Embeddable
public record PlanSetId(
        @Column(name = "plan_id", nullable = false) UUID planId,
        @Column(name = "exercise_position", nullable = false) int exercisePosition,
        @Column(name = "position", nullable = false) int position) implements Serializable {
}
