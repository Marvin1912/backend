package com.marvin.workout.repository;

import com.marvin.workout.entity.ChildEntity;
import java.util.List;
import org.springframework.data.repository.NoRepositoryBean;
import org.springframework.data.repository.Repository;

/**
 * Base of the repositories for the parts of a record.
 *
 * <p>Deliberately not a {@code JpaRepository}: its delete methods silently do nothing for entities that always count as new.</p>
 *
 * @param <T> the entity type
 * @param <I> the type of the key
 */
@NoRepositoryBean
public interface ChildRepository<T extends ChildEntity<I>, I> extends Repository<T, I> {

    /**
     * Inserts entities and writes them to the database at once.
     *
     * @param entities the entities
     * @param <S>      the type of the entities
     * @return the inserted entities
     */
    <S extends T> List<S> saveAllAndFlush(Iterable<S> entities);
}
