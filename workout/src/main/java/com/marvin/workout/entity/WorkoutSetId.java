package com.marvin.workout.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/**
 * Key of a {@link WorkoutSetEntity}.
 *
 * @param workoutId           the workout id
 * @param exercisePosition the position of the exercise within the workout
 * @param position         the position of the set within the exercise
 */
@Embeddable
public record WorkoutSetId(
        @Column(name = "workout_id", nullable = false) UUID workoutId,
        @Column(name = "exercise_position", nullable = false) int exercisePosition,
        @Column(name = "position", nullable = false) int position) implements Serializable {
}
