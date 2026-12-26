package com.marvin.grocery.dto;

import com.marvin.grocery.util.Quantities;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

/**
 * Request body for updating a receipt item's editable fields.
 *
 * @param name        updated name of the item
 * @param quantity    updated quantity
 * @param singlePrice updated price per unit in euros
 */
@Schema(description = "Fields to update on a receipt item")
public record UpdateReceiptItemRequest(

        @Schema(description = "Name of the purchased item", example = "Vollmilch 3,5%")
        @NotBlank
        String name,

        @Schema(type = "number", description = "Number of units, or weight in kg", example = "0.532")
        @NotNull
        @Positive
        @Digits(integer = 7, fraction = 3)
        Number quantity,

        // Intentionally @NotNull only — negative prices are allowed to represent discount /
        // "Preisvorteil" lines that the parser accepts. Do not add @Positive here.
        @Schema(description = "Price per unit in euros; may be negative for discount lines", example = "1.29")
        @NotNull
        BigDecimal singlePrice
) {

    /** Normalises the quantity, see {@link Quantities#canonical(Number)}. */
    public UpdateReceiptItemRequest {
        quantity = Quantities.canonical(quantity);
    }
}
