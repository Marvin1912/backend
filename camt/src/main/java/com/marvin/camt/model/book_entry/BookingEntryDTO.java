package com.marvin.camt.model.book_entry;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A single booking of a bank statement.
 *
 * @param creditDebitCode whether the booking is a credit or a debit
 * @param entryInfo       the type of the booking as described by the bank
 * @param amount          the amount
 * @param bookingDate     the booking date
 * @param firstOfMonth    the first day of the month of the booking date
 * @param debitName       the name of the payer
 * @param debitIban       the IBAN of the payer
 * @param creditName      the name of the recipient
 * @param creditIban      the IBAN of the recipient
 * @param additionalInfo  the remittance information
 * @param bankReference   the reference under which the bank knows this booking, {@code null} if it sends none;
 *                        only used to recognise the booking again and therefore not part of the API
 */
public record BookingEntryDTO(
        CreditDebitCodeDTO creditDebitCode,
        String entryInfo,
        BigDecimal amount,
        LocalDate bookingDate,
        LocalDate firstOfMonth,
        String debitName,
        String debitIban,
        String creditName,
        String creditIban,
        String additionalInfo,
        @JsonIgnore String bankReference
) {

    /** Creates a booking without a bank reference. */
    public BookingEntryDTO(
            CreditDebitCodeDTO creditDebitCode,
            String entryInfo,
            BigDecimal amount,
            LocalDate bookingDate,
            LocalDate firstOfMonth,
            String debitName,
            String debitIban,
            String creditName,
            String creditIban,
            String additionalInfo
    ) {
        this(creditDebitCode, entryInfo, amount, bookingDate, firstOfMonth, debitName, debitIban, creditName,
                creditIban, additionalInfo, null);
    }
}
