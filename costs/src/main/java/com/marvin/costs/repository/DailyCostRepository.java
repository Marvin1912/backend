package com.marvin.costs.repository;

import com.marvin.costs.entity.DailyCostEntity;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/** Repository for daily cost entities. */
@Repository
public interface DailyCostRepository extends JpaRepository<DailyCostEntity, Integer> {

    /**
     * Finds the daily cost entities of a day, the highest first. There should be one, but old imports left duplicates.
     *
     * @param costDate the cost date
     * @return the entities of the day
     */
    List<DailyCostEntity> findByCostDateOrderByValueDesc(LocalDate costDate);

    /**
     * Finds all daily cost entities with a cost date greater than or equal to the given date.
     *
     * @param localDate the date to compare against
     * @return the list of matching entities
     */
    List<DailyCostEntity> findByCostDateGreaterThanEqualOrderByCostDate(LocalDate localDate);

}
