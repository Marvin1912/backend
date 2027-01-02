package com.marvin.workout.repository;

import com.marvin.workout.entity.WorkoutSetEntity;
import com.marvin.workout.entity.WorkoutSetId;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/** Spring Data JPA repository for {@link WorkoutSetEntity}. */
@Repository("workoutWorkoutSetRepository")
public interface WorkoutSetRepository extends JpaRepository<WorkoutSetEntity, WorkoutSetId> {

    /**
     * Loads the sets of several workouts with a single statement.
     *
     * @param workoutIds the workout ids
     * @return the sets, those of each exercise in order
     */
    @Query("SELECT s FROM WorkoutModuleWorkoutSet s WHERE s.id.workoutId IN :workoutIds "
            + "ORDER BY s.id.workoutId, s.id.exercisePosition, s.id.position")
    List<WorkoutSetEntity> findAllByWorkoutIds(@Param("workoutIds") Collection<UUID> workoutIds);
}
