package com.marvin.costs.service;

import com.marvin.camt.model.book_entry.BookingEntryDTO;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Determines the key under which a booking is recognised when it is imported again. */
final class BookingKeys {

    private BookingKeys() {
    }

    /**
     * Assigns a key to every booking and drops bookings which several documents have in common. The key is the bank
     * reference. Without one it is a hash of the booking's fields plus the position among identical bookings of the same
     * document, so that two identical purchases count twice but an overlapping statement does not add them again.
     *
     * @param documents the bookings of each statement document
     * @return the distinct bookings by key
     */
    static Map<String, BookingEntryDTO> assign(List<List<BookingEntryDTO>> documents) {
        final Map<String, BookingEntryDTO> bookings = new LinkedHashMap<>();
        for (final List<BookingEntryDTO> document : documents) {
            final Map<String, Integer> occurrences = new HashMap<>();
            for (final BookingEntryDTO booking : document) {
                final String key;
                if (booking.bankReference() == null) {
                    final String hash = hash(booking);
                    key = "hash:" + hash + ":" + occurrences.merge(hash, 1, Integer::sum);
                } else {
                    key = "ref:" + booking.bankReference();
                }
                bookings.putIfAbsent(key, booking);
            }
        }
        return bookings;
    }

    private static String hash(BookingEntryDTO booking) {
        final BigDecimal amount = booking.amount();
        // The length prefix keeps the field borders unambiguous
        final String fields = Stream.of(
                        booking.creditDebitCode(), booking.entryInfo(),
                        amount == null ? null : amount.stripTrailingZeros().toPlainString(), booking.bookingDate(),
                        booking.debitName(), booking.debitIban(), booking.creditName(), booking.creditIban(),
                        booking.additionalInfo())
                .map(field -> field == null ? "-" : field.toString().length() + ":" + field)
                .collect(Collectors.joining("|"));
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(fields.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
