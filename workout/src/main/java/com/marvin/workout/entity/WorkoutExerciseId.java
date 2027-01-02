package com.marvin.workout.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/**
 * Key of a {@link WorkoutExerciseEntity}.
 *
 * @param workoutId   the workout id
 * @param position the position of the exercise within the workout
 */
@Embeddable
public record WorkoutExerciseId(
        @Column(name = "workout_id", nullable = false) UUID workoutId,
        @Column(name = "position", nullable = false) int position) implements Serializable {
}
