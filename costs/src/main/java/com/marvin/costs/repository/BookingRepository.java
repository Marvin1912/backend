package com.marvin.costs.repository;

import com.marvin.costs.entity.BookingEntity;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Repository of the imported bookings. */
public interface BookingRepository extends JpaRepository<BookingEntity, Long> {

    /**
     * Finds the bookings with the given keys.
     *
     * @param bookingKeys the keys
     * @return the bookings which are already stored
     */
    List<BookingEntity> findByBookingKeyIn(Collection<String> bookingKeys);

    /**
     * Finds the bookings of a period in a stable order.
     *
     * @param from the first day, inclusive
     * @param to   the last day, inclusive
     * @return the bookings
     */
    List<BookingEntity> findByBookingDateBetweenOrderByBookingDateAscIdAsc(LocalDate from, LocalDate to);
}
