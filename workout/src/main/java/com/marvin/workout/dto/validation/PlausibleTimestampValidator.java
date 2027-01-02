package com.marvin.workout.dto.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.time.Instant;

/** Validates {@link PlausibleTimestamp}. */
public class PlausibleTimestampValidator implements ConstraintValidator<PlausibleTimestamp, Instant> {

    private static final Instant FIRST = Instant.parse("2000-01-01T00:00:00Z");
    private static final Instant END = Instant.parse("2101-01-01T00:00:00Z");

    @Override
    public boolean isValid(final Instant value, final ConstraintValidatorContext context) {
        return value == null || !value.isBefore(FIRST) && value.isBefore(END);
    }
}
