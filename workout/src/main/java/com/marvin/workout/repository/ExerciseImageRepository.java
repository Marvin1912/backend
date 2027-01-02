package com.marvin.workout.repository;

import com.marvin.workout.entity.ExerciseImageEntity;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Spring Data JPA repository for {@link ExerciseImageEntity}. Images are immutable once stored. */
@Repository("workoutExerciseImageRepository")
public interface ExerciseImageRepository extends JpaRepository<ExerciseImageEntity, UUID> {

    /**
     * Stores an image. An already existing image with the same id is kept unchanged.
     *
     * <p>Native, because simultaneous uploads of the same image must all succeed: {@code save} would let all but one fail.</p>
     *
     * @param id          the image id
     * @param content     the image bytes
     * @param contentType the media type of the image
     */
    @Transactional
    @Modifying
    @Query(value = "INSERT INTO workout.exercise_image (id, content, content_type) VALUES (:id, :content, :contentType) "
            + "ON CONFLICT (id) DO NOTHING", nativeQuery = true)
    void insertIfAbsent(@Param("id") UUID id, @Param("content") byte[] content, @Param("contentType") String contentType);
}
