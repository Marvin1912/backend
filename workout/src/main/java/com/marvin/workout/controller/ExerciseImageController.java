package com.marvin.workout.controller;

import com.marvin.workout.service.ExerciseImageService;
import java.time.Duration;
import java.util.UUID;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/** REST endpoints for exercise images. */
@RestController("workoutExerciseImageController")
@RequestMapping("/workout/images")
public class ExerciseImageController {

    private static final int MAX_IMAGE_SIZE = 2 * 1024 * 1024;
    private static final Duration CACHE_DURATION = Duration.ofDays(365);

    private final ExerciseImageService service;

    /**
     * Creates the controller.
     *
     * @param service the image service
     */
    public ExerciseImageController(final ExerciseImageService service) {
        this.service = service;
    }

    /**
     * Stores a JPEG image of at most 2 MB under a client generated id.
     *
     * @param id      the image id
     * @param request the request whose body is the image
     * @return 204 No Content
     */
    @PutMapping("/{id}")
    public Mono<ResponseEntity<Void>> putImage(@PathVariable final UUID id, final ServerHttpRequest request) {
        // Read the body by hand: @RequestBody byte[] is capped at the 256 KB codec limit.
        return DataBufferUtils.join(request.getBody(), MAX_IMAGE_SIZE)
                .map(ExerciseImageController::toBytes)
                .defaultIfEmpty(new byte[0])
                .flatMap(content -> Mono.<Void>fromRunnable(() -> service.save(id, content))
                        .subscribeOn(Schedulers.boundedElastic()))
                .thenReturn(ResponseEntity.noContent().build());
    }

    /**
     * Returns a stored image. Images never change, so clients may cache them indefinitely.
     *
     * @param id the image id
     * @return the JPEG, or 404 if unknown
     */
    @GetMapping("/{id}")
    public Mono<ResponseEntity<byte[]>> getImage(@PathVariable final UUID id) {
        return Mono.fromCallable(() -> service.find(id))
                .subscribeOn(Schedulers.boundedElastic())
                .map(image -> image
                        .map(content -> ResponseEntity.ok()
                                .contentType(MediaType.IMAGE_JPEG)
                                .cacheControl(CacheControl.maxAge(CACHE_DURATION).immutable())
                                .body(content))
                        .orElseGet(() -> ResponseEntity.notFound().build()));
    }

    private static byte[] toBytes(final DataBuffer buffer) {
        final byte[] content = new byte[buffer.readableByteCount()];
        buffer.read(content);
        DataBufferUtils.release(buffer);
        return content;
    }
}
