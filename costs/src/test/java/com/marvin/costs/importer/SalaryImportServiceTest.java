package com.marvin.costs.importer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.marvin.camt.model.book_entry.BookingEntryDTO;
import com.marvin.camt.model.book_entry.CreditDebitCodeDTO;
import com.marvin.common.costs.SalaryDTO;
import com.marvin.costs.entity.SalaryEntity;
import com.marvin.costs.repository.SalaryRepository;
import com.marvin.influxdb.costs.salary.service.SalaryImport;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Flux;

@ExtendWith(MockitoExtension.class)
class SalaryImportServiceTest {

    private static final LocalDate MONTH = LocalDate.of(2026, 3, 1);
    private static final String EMPLOYER = "DE00000000000000000001";

    @Mock
    private SalaryRepository repository;
    @Mock
    private SalaryImport influx;
    @Captor
    private ArgumentCaptor<SalaryEntity> saved;

    @Test
    void addsUpAllSalariesOfAMonth() {
        service().importSalary(Flux.just(salary("2000.00"), salary("300.00"))).blockLast();

        verify(repository).save(saved.capture());
        assertThat(saved.getValue().getValue()).isEqualByComparingTo("2300.00");
        verify(influx).importCost(new SalaryDTO(MONTH, new BigDecimal("2300.00")));
    }

    @Test
    void raisesThePersistedValue() {
        final SalaryEntity persisted = new SalaryEntity(MONTH, new BigDecimal("2000.00"));
        when(repository.findBySalaryDate(MONTH)).thenReturn(Optional.of(persisted));

        service().importData(null, new SalaryDTO(MONTH, new BigDecimal("2300.00")));

        verify(repository).save(persisted);
        assertThat(persisted.getValue()).isEqualByComparingTo("2300.00");
    }

    private SalaryImportService service() {
        return new SalaryImportService(() -> Set.of(EMPLOYER), repository, influx);
    }

    private static BookingEntryDTO salary(String amount) {
        return new BookingEntryDTO(CreditDebitCodeDTO.CRDT, "Gehalt", new BigDecimal(amount), MONTH.plusDays(10), MONTH,
                "Firma", EMPLOYER, "Erika", "n/a", null);
    }
}
