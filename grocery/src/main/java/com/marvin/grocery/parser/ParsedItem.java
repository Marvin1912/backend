package com.marvin.grocery.parser;

import com.marvin.grocery.util.Quantities;
import java.math.BigDecimal;

/**
 * Represents a single parsed item from a raw OCR receipt text.
 *
 * @param name        name of the item as read from the receipt
 * @param singlePrice price per unit of the item
 * @param quantity    number of units purchased, or the weight in kg for weighed goods
 * @param price       total line price (singlePrice × quantity)
 */
public record ParsedItem(String name, BigDecimal singlePrice, Number quantity, BigDecimal price) {

    /** Normalises the quantity, see {@link Quantities#canonical(Number)}. */
    public ParsedItem {
        quantity = Quantities.canonical(quantity);
    }
}
