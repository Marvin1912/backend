package com.marvin.grocery.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Verifies that whole and fractional quantities are serialised, deserialised and validated correctly. */
@DisplayName("Receipt item quantity")
class ReceiptItemQuantityTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    @DisplayName("a whole quantity read from the database serialises as an integer")
    void wholeQuantity_serialisesAsInteger() throws JsonProcessingException {
        final String json = mapper.writeValueAsString(
                new ReceiptItemDTO(1L, "Milch", BigDecimal.ONE, new BigDecimal("2.000"), new BigDecimal("2.00")));

        assertTrue(json.contains("\"quantity\":2,"), json);
    }

    @Test
    @DisplayName("a fractional quantity serialises with its decimals")
    void fractionalQuantity_serialisesAsDecimal() throws JsonProcessingException {
        final String json = mapper.writeValueAsString(
                new ReceiptItemDTO(1L, "Bananen", BigDecimal.ONE, new BigDecimal("0.500"), new BigDecimal("0.50")));

        assertTrue(json.contains("\"quantity\":0.5,"), json);
    }

    @Test
    @DisplayName("a fractional quantity in a request is not truncated")
    void fractionalRequestQuantity_isKept() throws JsonProcessingException {
        final UpdateReceiptItemRequest request = read("0.532");

        assertEquals(new BigDecimal("0.532"), request.quantity());
        assertTrue(validator.validate(request).isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "0.0", "-0.5", "0.0001", "100000000", "null"})
    @DisplayName("a quantity the column cannot hold or that is not positive is rejected")
    void unusableQuantity_isRejected(String quantity) throws JsonProcessingException {
        assertFalse(validator.validate(read(quantity)).isEmpty());
    }

    private UpdateReceiptItemRequest read(String quantity) throws JsonProcessingException {
        return mapper.readValue(
                "{\"name\":\"Bananen\",\"quantity\":" + quantity + ",\"singlePrice\":1.99}", UpdateReceiptItemRequest.class);
    }
}
