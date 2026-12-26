package com.marvin.grocery.dto;

import com.marvin.grocery.entity.Supermarket;
import com.marvin.grocery.util.Quantities;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Data Transfer Object representing a single historical price data point for a product.
 *
 * @param date        effective purchase date (the receipt's receiptDate, falling back to its creationDate)
 * @param singlePrice price per unit at this purchase
 * @param quantity    number of units purchased
 * @param supermarket supermarket where this purchase was made; null if not set
 * @param receiptId   id of the receipt this purchase belongs to
 * @param articleName display name of the {@code Article} that contributed this purchase; lets a
 *                    merged group's history be traced back to the specific name variant it came from
 * @param articleId   id of the {@code Article} that contributed this purchase; lets a client act on the
 *                    specific article (e.g. reassign or unassign it) without matching by name
 */
@Schema(description = "A single historical price data point for a product")
public record PriceHistoryPointDTO(
        @Schema(description = "Effective purchase date (receiptDate, falling back to creationDate)")
        LocalDate date,

        @Schema(description = "Price per unit at this purchase", example = "1.29")
        BigDecimal singlePrice,

        @Schema(type = "number", description = "Number of units, or weight in kg", example = "0.532")
        Number quantity,

        @Schema(description = "Supermarket where this purchase was made; null if not set")
        Supermarket supermarket,

        @Schema(description = "Id of the receipt this purchase belongs to")
        UUID receiptId,

        @Schema(description = "Display name of the Article that contributed this purchase", example = "Vollmilch")
        String articleName,

        @Schema(description = "Id of the Article that contributed this purchase", example = "42")
        Long articleId
) {

    /** Normalises the quantity, see {@link Quantities#canonical(Number)}. */
    public PriceHistoryPointDTO {
        quantity = Quantities.canonical(quantity);
    }
}
