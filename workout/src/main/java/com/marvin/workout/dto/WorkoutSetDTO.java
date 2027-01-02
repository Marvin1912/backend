package com.marvin.workout.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * A performed set.
 *
 * @param reps     the repetitions done
 * @param weightKg the optional weight used
 */
@JsonInclude(JsonInclude.Include.ALWAYS)
public record WorkoutSetDTO(
        @NotNull(message = "Wiederholungen fehlen")
        @Min(value = 1, message = "Wiederholungen müssen zwischen 1 und 999 liegen")
        @Max(value = 999, message = "Wiederholungen müssen zwischen 1 und 999 liegen")
        Integer reps,
        @DecimalMin(value = "0", message = "Gewicht muss zwischen 0 und 9999,99 liegen")
        @DecimalMax(value = "9999.99", message = "Gewicht muss zwischen 0 und 9999,99 liegen")
        @Digits(integer = Integer.MAX_VALUE, fraction = 2, message = "Gewicht darf höchstens 2 Nachkommastellen haben")
        BigDecimal weightKg) {
}
