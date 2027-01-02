package com.marvin.workout.repository;

import com.marvin.workout.entity.PlanSetEntity;
import com.marvin.workout.entity.PlanSetId;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/** Spring Data JPA repository for {@link PlanSetEntity}. */
@Repository("workoutPlanSetRepository")
public interface PlanSetRepository extends JpaRepository<PlanSetEntity, PlanSetId> {

    /**
     * Loads the sets of several plans with a single statement.
     *
     * @param planIds the plan ids
     * @return the sets, those of each exercise in order
     */
    @Query("SELECT s FROM WorkoutModulePlanSet s WHERE s.id.planId IN :planIds "
            + "ORDER BY s.id.planId, s.id.exercisePosition, s.id.position")
    List<PlanSetEntity> findAllByPlanIds(@Param("planIds") Collection<UUID> planIds);
}
