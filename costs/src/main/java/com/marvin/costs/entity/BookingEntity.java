package com.marvin.costs.entity;

import com.marvin.camt.model.book_entry.BookingEntryDTO;
import com.marvin.camt.model.book_entry.CreditDebitCodeDTO;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/** JPA entity of a single imported booking. */
@Entity
@Table(name = "booking", schema = "finance")
public class BookingEntity extends BasicEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "booking_key", nullable = false, updatable = false)
    private String bookingKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "credit_debit_code", nullable = false, updatable = false)
    private CreditDebitCodeDTO creditDebitCode;

    @Column(name = "booking_date", nullable = false, updatable = false)
    private LocalDate bookingDate;

    @Column(name = "amount", nullable = false, updatable = false)
    private BigDecimal amount;

    @Column(name = "entry_info", updatable = false)
    private String entryInfo;

    @Column(name = "debit_name", updatable = false)
    private String debitName;

    @Column(name = "debit_iban", updatable = false)
    private String debitIban;

    @Column(name = "credit_name", updatable = false)
    private String creditName;

    @Column(name = "credit_iban", updatable = false)
    private String creditIban;

    @Column(name = "additional_info", updatable = false)
    private String additionalInfo;

    /** Default constructor required by JPA. */
    public BookingEntity() {
        // NOOP
    }

    /**
     * Creates the entity of a booking.
     *
     * @param bookingKey the key under which the booking is recognised
     * @param booking    the parsed booking
     * @return the new entity
     */
    public static BookingEntity of(String bookingKey, BookingEntryDTO booking) {
        final BookingEntity entity = new BookingEntity();
        entity.bookingKey = bookingKey;
        entity.creditDebitCode = booking.creditDebitCode();
        entity.bookingDate = booking.bookingDate();
        entity.amount = booking.amount();
        entity.entryInfo = booking.entryInfo();
        entity.debitName = booking.debitName();
        entity.debitIban = booking.debitIban();
        entity.creditName = booking.creditName();
        entity.creditIban = booking.creditIban();
        entity.additionalInfo = booking.additionalInfo();
        return entity;
    }

    /**
     * Returns the key of the booking.
     *
     * @return the booking key
     */
    public String getBookingKey() {
        return bookingKey;
    }

    /**
     * Returns the booking in its parsed form.
     *
     * @return the booking
     */
    public BookingEntryDTO toDto() {
        return new BookingEntryDTO(creditDebitCode, entryInfo, amount, bookingDate, bookingDate.withDayOfMonth(1),
                debitName, debitIban, creditName, creditIban, additionalInfo,
                bookingKey.startsWith("ref:") ? bookingKey.substring("ref:".length()) : null);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof BookingEntity that && Objects.equals(bookingKey, that.bookingKey);
    }

    @Override
    public int hashCode() {
        return Objects.hash(bookingKey);
    }
}
