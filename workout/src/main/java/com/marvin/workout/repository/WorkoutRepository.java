package com.marvin.workout.repository;

import com.marvin.workout.entity.WorkoutEntity;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/** Spring Data JPA repository for {@link WorkoutEntity}. */
@Repository("workoutWorkoutRepository")
public interface WorkoutRepository extends JpaRepository<WorkoutEntity, UUID> {

    /**
     * Loads workouts in the order of their last change.
     *
     * @param ids the workout ids
     * @return the known workouts, ordered by revision
     */
    List<WorkoutEntity> findAllByIdInOrderByRevision(Collection<UUID> ids);
}
