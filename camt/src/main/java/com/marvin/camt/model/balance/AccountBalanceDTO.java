package com.marvin.camt.model.balance;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * The booked balance of an account at the end of a day.
 *
 * @param accountId   the IBAN, or the bank's own identification of an account without one
 * @param balanceDate the day
 * @param amount      the balance, negative if the account is overdrawn
 * @param currency    the ISO code of the currency
 */
public record AccountBalanceDTO(String accountId, LocalDate balanceDate, BigDecimal amount, String currency) {

}
