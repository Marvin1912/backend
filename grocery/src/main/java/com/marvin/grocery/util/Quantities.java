package com.marvin.grocery.util;

import java.math.BigDecimal;

/**
 * Canonical representation of purchase quantities: whole numbers are exposed as {@link Integer}, so they
 * serialise exactly as before (e.g. {@code 2}), fractional ones (weighed goods) as {@link BigDecimal}.
 */
public final class Quantities {

    private Quantities() {
    }

    /**
     * Converts any numeric quantity to its canonical representation.
     *
     * @param quantity the quantity, may be null
     * @return an Integer for whole values within the int range, otherwise a BigDecimal without trailing
     *         zeros; null if the input is null
     */
    public static Number canonical(Number quantity) {
        if (quantity == null) {
            return null;
        }
        final BigDecimal stripped = toDecimal(quantity).stripTrailingZeros();
        if (stripped.scale() <= 0 && stripped.abs().compareTo(BigDecimal.valueOf(Integer.MAX_VALUE)) <= 0) {
            return stripped.intValueExact();
        }
        return stripped;
    }

    /**
     * Converts any numeric quantity to a BigDecimal for calculations and persistence.
     *
     * @param quantity the quantity, not null
     * @return the quantity as BigDecimal
     */
    public static BigDecimal toDecimal(Number quantity) {
        return new BigDecimal(quantity.toString());
    }
}
