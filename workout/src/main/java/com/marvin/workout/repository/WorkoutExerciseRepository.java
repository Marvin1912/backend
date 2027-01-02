package com.marvin.workout.repository;

import com.marvin.workout.entity.WorkoutExerciseEntity;
import com.marvin.workout.entity.WorkoutExerciseId;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/** Spring Data JPA repository for {@link WorkoutExerciseEntity}. */
@Repository("workoutWorkoutExerciseRepository")
public interface WorkoutExerciseRepository extends JpaRepository<WorkoutExerciseEntity, WorkoutExerciseId> {

    /**
     * Loads the exercises of several workouts with a single statement.
     *
     * @param workoutIds the workout ids
     * @return the exercises, those of each workout in order
     */
    @Query("SELECT e FROM WorkoutModuleWorkoutExercise e WHERE e.id.workoutId IN :workoutIds ORDER BY e.id.workoutId, e.id.position")
    List<WorkoutExerciseEntity> findAllByWorkoutIds(@Param("workoutIds") Collection<UUID> workoutIds);

    /**
     * Deletes the exercises of a workout at once; the database deletes their sets along with them (ON DELETE CASCADE).
     *
     * @param workoutId the workout id
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM WorkoutModuleWorkoutExercise e WHERE e.id.workoutId = :workoutId")
    void deleteAllByWorkoutId(@Param("workoutId") UUID workoutId);
}
