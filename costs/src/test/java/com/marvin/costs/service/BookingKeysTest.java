package com.marvin.costs.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.marvin.camt.model.book_entry.BookingEntryDTO;
import com.marvin.camt.model.book_entry.CreditDebitCodeDTO;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class BookingKeysTest {

    private static final LocalDate DAY = LocalDate.of(2026, 3, 4);

    @Test
    void bookingWithBankReferenceCountsOnceAcrossDocuments() {
        final Map<String, BookingEntryDTO> keyed = BookingKeys.assign(List.of(
                List.of(booking("REF-1", "5.00")), List.of(booking("REF-1", "5.00"), booking("REF-2", "5.00"))));

        assertThat(keyed).hasSize(2);
    }

    @Test
    void identicalBookingsOfOneDocumentCountSeparately() {
        final Map<String, BookingEntryDTO> keyed = BookingKeys.assign(List.of(
                List.of(booking(null, "5.00"), booking(null, "5.00"))));

        assertThat(keyed).hasSize(2);
    }

    @Test
    void overlappingDocumentsCountEachBookingOnce() {
        final Map<String, BookingEntryDTO> keyed = BookingKeys.assign(List.of(
                List.of(booking(null, "5.00")),
                List.of(booking(null, "5.0"), booking(null, "5.00"), booking(null, "6.00"))));

        assertThat(keyed).hasSize(3);
    }

    @Test
    void keysDoNotDependOnTheImportRun() {
        assertThat(BookingKeys.assign(List.of(List.of(booking(null, "5.00")))).keySet())
                .isEqualTo(BookingKeys.assign(List.of(List.of(booking(null, "5")))).keySet());
    }

    private static BookingEntryDTO booking(String reference, String amount) {
        return new BookingEntryDTO(CreditDebitCodeDTO.DBIT, "Kauf", new BigDecimal(amount), DAY, DAY.withDayOfMonth(1),
                "Erika", "n/a", "Laden", "n/a", null, reference);
    }
}
