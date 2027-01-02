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

/** JPA entity representing an exercise within a {@link WorkoutEntity}. */
@Getter
@Setter
@Entity(name = "WorkoutModuleWorkoutExercise")
@Immutable
@Table(name = "workout_exercise", schema = "workout")
public class WorkoutExerciseEntity extends ChildEntity<WorkoutExerciseId> {

    @EmbeddedId
    private WorkoutExerciseId id;

    @Column(name = "exercise_id", nullable = false)
    private UUID exerciseId;

    @Column(name = "exercise_name", nullable = false, length = 120)
    private String exerciseName;

    @Override
    public boolean equals(final Object o) {
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        final WorkoutExerciseEntity that = (WorkoutExerciseEntity) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }
}
