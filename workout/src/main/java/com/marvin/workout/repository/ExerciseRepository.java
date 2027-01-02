package com.marvin.workout.repository;

import com.marvin.workout.entity.ExerciseEntity;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/** Spring Data JPA repository for {@link ExerciseEntity}. */
@Repository("workoutExerciseRepository")
public interface ExerciseRepository extends JpaRepository<ExerciseEntity, UUID> {

    /**
     * Loads exercises in the order of their last change.
     *
     * @param ids the exercise ids
     * @return the known exercises, ordered by revision
     */
    List<ExerciseEntity> findAllByIdInOrderByRevision(Collection<UUID> ids);
}
