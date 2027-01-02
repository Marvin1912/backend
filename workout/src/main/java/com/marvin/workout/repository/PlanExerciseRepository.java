package com.marvin.workout.repository;

import com.marvin.workout.entity.PlanExerciseEntity;
import com.marvin.workout.entity.PlanExerciseId;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/** Spring Data JPA repository for {@link PlanExerciseEntity}. */
@Repository("workoutPlanExerciseRepository")
public interface PlanExerciseRepository extends JpaRepository<PlanExerciseEntity, PlanExerciseId> {

    /**
     * Loads the exercises of several plans with a single statement.
     *
     * @param planIds the plan ids
     * @return the exercises, those of each plan in order
     */
    @Query("SELECT e FROM WorkoutModulePlanExercise e WHERE e.id.planId IN :planIds ORDER BY e.id.planId, e.id.position")
    List<PlanExerciseEntity> findAllByPlanIds(@Param("planIds") Collection<UUID> planIds);

    /**
     * Deletes the exercises of a plan at once; the database deletes their sets along with them (ON DELETE CASCADE).
     *
     * @param planId the plan id
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM WorkoutModulePlanExercise e WHERE e.id.planId = :planId")
    void deleteAllByPlanId(@Param("planId") UUID planId);
}
