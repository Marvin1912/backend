package com.marvin.workout.entity;

import jakarta.persistence.MappedSuperclass;
import org.springframework.data.domain.Persistable;

/**
 * Part of a plan or workout.
 *
 * <p>The parts of a record are never updated, only deleted and inserted again. Saving therefore always means inserting: without this,
 * Spring Data would look up every row first because the key is already set.</p>
 *
 * @param <I> the type of the key
 */
@MappedSuperclass
public abstract class ChildEntity<I> implements Persistable<I> {

    @Override
    public boolean isNew() {
        return true;
    }
}
