package com.marvin.workout.repository;

import com.marvin.workout.entity.PlanEntity;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/** Spring Data JPA repository for {@link PlanEntity}. */
@Repository("workoutPlanRepository")
public interface PlanRepository extends JpaRepository<PlanEntity, UUID> {

    /**
     * Loads plans in the order of their last change.
     *
     * @param ids the plan ids
     * @return the known plans, ordered by revision
     */
    List<PlanEntity> findAllByIdInOrderByRevision(Collection<UUID> ids);
}
