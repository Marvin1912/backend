package com.marvin.workout.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.buffer.DataBufferLimitException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Maps exceptions of the workout module to HTTP responses. */
@RestControllerAdvice(name = "workoutExceptionHandler", basePackages = "com.marvin.workout")
public class WorkoutExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(WorkoutExceptionHandler.class);

    /**
     * Handles request bodies exceeding the size limit.
     *
     * @param exception the exception
     * @return 413 Payload Too Large
     */
    @ExceptionHandler(DataBufferLimitException.class)
    public ResponseEntity<Void> handleTooLarge(final DataBufferLimitException exception) {
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).build();
    }

    /**
     * Handles invalid input.
     *
     * @param exception the exception
     * @return 400 Bad Request
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Void> handleInvalidInput(final IllegalArgumentException exception) {
        LOGGER.warn("Invalid request", exception);
        return ResponseEntity.badRequest().build();
    }
}
