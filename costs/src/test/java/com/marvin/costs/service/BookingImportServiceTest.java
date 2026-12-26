package com.marvin.costs.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.marvin.camt.model.book_entry.BookingEntryDTO;
import com.marvin.camt.model.book_entry.CreditDebitCodeDTO;
import com.marvin.costs.entity.BookingEntity;
import com.marvin.costs.importer.DailyCostImportService;
import com.marvin.costs.importer.MonthlyCostImportService;
import com.marvin.costs.importer.SalaryImportService;
import com.marvin.costs.importer.SpecialCostImportService;
import com.marvin.costs.repository.BookingRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Flux;

@ExtendWith(MockitoExtension.class)
class BookingImportServiceTest {

    private static final LocalDate DAY = LocalDate.of(2026, 2, 27);

    @Mock
    private BookingRepository bookingRepository;
    @Mock
    private MonthlyCostImportService monthlyCostImportService;
    @Mock
    private SpecialCostImportService specialCostImportService;
    @Mock
    private SalaryImportService salaryImportService;
    @Mock
    private DailyCostImportService dailyCostImportService;
    @InjectMocks
    private BookingImportService bookingImportService;
    @Captor
    private ArgumentCaptor<List<BookingEntity>> saved;
    @Captor
    private ArgumentCaptor<Flux<BookingEntryDTO>> imported;

    @BeforeEach
    void importersDoNothing() {
        when(monthlyCostImportService.importMonthlyCost(any())).thenReturn(Flux.empty());
        when(specialCostImportService.importSpecialCost(any())).thenReturn(Flux.empty());
        when(salaryImportService.importSalary(any())).thenReturn(Flux.empty());
        when(dailyCostImportService.importDailyCost(any())).thenReturn(Flux.empty());
    }

    @Test
    void storesOnlyUnknownBookingsAndImportsAllKnownOnesOfTheMonth() {
        final BookingEntity known = BookingEntity.of("ref:A", booking("A"));
        final BookingEntity added = BookingEntity.of("ref:B", booking("B"));
        when(bookingRepository.findByBookingKeyIn(any())).thenReturn(List.of(known));
        when(bookingRepository.findByBookingDateBetweenOrderByBookingDateAscIdAsc(
                LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 28))).thenReturn(List.of(known, added));

        bookingImportService.importStatements(List.of(List.of(booking("A"), booking("B"))));

        verify(bookingRepository).saveAll(saved.capture());
        assertThat(saved.getValue()).extracting(BookingEntity::getBookingKey).containsExactly("ref:B");
        verify(monthlyCostImportService).importMonthlyCost(imported.capture());
        assertThat(imported.getValue().collectList().block()).containsExactly(booking("A"), booking("B"));
    }

    private static BookingEntryDTO booking(String reference) {
        return new BookingEntryDTO(CreditDebitCodeDTO.DBIT, "Kauf", BigDecimal.TEN, DAY, DAY.withDayOfMonth(1),
                "Erika", "n/a", "Laden", "n/a", "info", reference);
    }
}
