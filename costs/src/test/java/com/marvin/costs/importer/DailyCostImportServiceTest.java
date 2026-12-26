package com.marvin.costs.importer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.marvin.camt.model.book_entry.BookingEntryDTO;
import com.marvin.camt.model.book_entry.CreditDebitCodeDTO;
import com.marvin.common.costs.DailyCostDTO;
import com.marvin.costs.entity.DailyCostEntity;
import com.marvin.costs.repository.DailyCostRepository;
import com.marvin.influxdb.costs.daily.service.DailyCostImport;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Flux;

@ExtendWith(MockitoExtension.class)
class DailyCostImportServiceTest {

    private static final LocalDate DAY = LocalDate.of(2026, 3, 4);

    @Mock
    private DailyCostRepository repository;
    @Mock
    private DailyCostImport influx;
    @Captor
    private ArgumentCaptor<DailyCostEntity> saved;

    @Test
    void aHigherAmountUpdatesTheRowOfTheDayWithItsDescription() {
        final DailyCostEntity persisted = new DailyCostEntity(DAY, new BigDecimal("10.00"), "|REWE");
        when(repository.findByCostDateOrderByValueDesc(DAY)).thenReturn(List.of(persisted));

        service().importData(null, new DailyCostDTO(DAY, new BigDecimal("15.00"), "|REWE|EDEKA"));

        verify(repository).save(saved.capture());
        assertThat(saved.getValue()).isSameAs(persisted);
        assertThat(saved.getValue().getValue()).isEqualByComparingTo("15.00");
        assertThat(saved.getValue().getDescription()).isEqualTo("|REWE|EDEKA");
    }

    @Test
    void theHighestOfDuplicateRowsIsUpdated() {
        final DailyCostEntity highest = new DailyCostEntity(DAY, new BigDecimal("20.00"), "|REWE|EDEKA");
        final DailyCostEntity other = new DailyCostEntity(DAY, new BigDecimal("10.00"), "|REWE");
        when(repository.findByCostDateOrderByValueDesc(DAY)).thenReturn(List.of(highest, other));

        service().importData(null, new DailyCostDTO(DAY, new BigDecimal("25.00"), "|REWE|EDEKA|LIDL"));

        verify(repository).save(saved.capture());
        assertThat(saved.getValue()).isSameAs(highest);
    }

    @Test
    void cutsADescriptionWhichIsLongerThanTheColumn() {
        service().importData(null, new DailyCostDTO(DAY, BigDecimal.ONE, "x".repeat(600)));

        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getDescription()).hasSize(512);
    }

    /** More days than the buffers of the reactive operators hold, like a statement file over several months. */
    @Test
    void importsManyDaysAtOnce() {
        final DailyCostImportService self = mock(DailyCostImportService.class);
        final Flux<BookingEntryDTO> bookings = Flux.fromStream(IntStream.range(0, 400).mapToObj(i -> {
            final LocalDate day = DAY.plusDays(i);
            return new BookingEntryDTO(CreditDebitCodeDTO.DBIT, "Kauf", BigDecimal.ONE, day, day.withDayOfMonth(1),
                    "Erika", "n/a", "REWE", "n/a", null);
        }));

        final List<String> messages = new DailyCostImportService(repository, influx, self)
                .importDailyCost(bookings).collectList().block(Duration.ofSeconds(10));

        assertThat(messages).hasSize(400);
        verify(self).importData(any(), org.mockito.ArgumentMatchers.eq(new DailyCostDTO(DAY, BigDecimal.ONE, "|REWE")));
    }

    private DailyCostImportService service() {
        return new DailyCostImportService(repository, influx, null);
    }
}
