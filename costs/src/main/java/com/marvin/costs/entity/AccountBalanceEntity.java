package com.marvin.costs.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/** JPA entity of the closing balance of an account on one day. */
@Entity
@Table(name = "account_balance", schema = "finance")
public class AccountBalanceEntity extends BasicEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "account_id", nullable = false, updatable = false)
    private String accountId;

    @Column(name = "balance_date", nullable = false, updatable = false)
    private LocalDate balanceDate;

    @Column(name = "amount", nullable = false)
    private BigDecimal amount;

    @Column(name = "currency", nullable = false)
    private String currency;

    /** Default constructor required by JPA. */
    public AccountBalanceEntity() {
        // NOOP
    }

    /**
     * Creates the entity of an account and day.
     *
     * @param accountId   the identification of the account
     * @param balanceDate the day
     */
    public AccountBalanceEntity(String accountId, LocalDate balanceDate) {
        this.accountId = accountId;
        this.balanceDate = balanceDate;
    }

    /**
     * Sets the balance.
     *
     * @param newAmount   the amount, negative if the account is overdrawn
     * @param newCurrency the ISO code of the currency
     */
    public void setBalance(BigDecimal newAmount, String newCurrency) {
        this.amount = newAmount;
        this.currency = newCurrency;
    }

    /**
     * Returns the identification of the account.
     *
     * @return the IBAN or the bank's own identification
     */
    public String getAccountId() {
        return accountId;
    }

    /**
     * Returns the day of the balance.
     *
     * @return the day
     */
    public LocalDate getBalanceDate() {
        return balanceDate;
    }

    /**
     * Returns the balance.
     *
     * @return the amount, negative if the account is overdrawn
     */
    public BigDecimal getAmount() {
        return amount;
    }

    /**
     * Returns the currency.
     *
     * @return the ISO code
     */
    public String getCurrency() {
        return currency;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof AccountBalanceEntity that && Objects.equals(accountId, that.accountId)
                && Objects.equals(balanceDate, that.balanceDate);
    }

    @Override
    public int hashCode() {
        return Objects.hash(accountId, balanceDate);
    }

    /** Without account and amount, so that they do not end up in the log. */
    @Override
    public String toString() {
        return "AccountBalanceEntity{id=" + id + ", balanceDate=" + balanceDate + '}';
    }
}
