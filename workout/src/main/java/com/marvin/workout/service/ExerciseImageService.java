package com.marvin.workout.service;

import com.marvin.workout.entity.ExerciseImageEntity;
import com.marvin.workout.repository.ExerciseImageRepository;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Manages exercise images.
 *
 * <p>Clients convert images to JPEG before uploading; any other format, such as PNG or HEIC, is rejected.</p>
 */
@Service("workoutExerciseImageService")
public class ExerciseImageService {

    private static final String CONTENT_TYPE = "image/jpeg";
    private static final byte[] JPEG_SIGNATURE = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};

    private final ExerciseImageRepository repository;

    /**
     * Creates the service.
     *
     * @param repository the image repository
     */
    public ExerciseImageService(final ExerciseImageRepository repository) {
        this.repository = repository;
    }

    /**
     * Stores a JPEG image. An already existing image with the same id is kept unchanged.
     *
     * @param id      the image id
     * @param content the JPEG bytes
     * @throws IllegalArgumentException if the content is not a JPEG
     */
    public void save(final UUID id, final byte[] content) {
        if (content.length < JPEG_SIGNATURE.length
                || !Arrays.equals(content, 0, JPEG_SIGNATURE.length, JPEG_SIGNATURE, 0, JPEG_SIGNATURE.length)) {
            throw new IllegalArgumentException("Image content is not a JPEG");
        }
        repository.insertIfAbsent(id, content, CONTENT_TYPE);
    }

    /**
     * Looks up an image.
     *
     * @param id the image id
     * @return the image bytes, or empty if unknown
     */
    public Optional<byte[]> find(final UUID id) {
        return repository.findById(id).map(ExerciseImageEntity::getContent);
    }
}
