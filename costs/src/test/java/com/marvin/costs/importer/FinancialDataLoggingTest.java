package com.marvin.costs.importer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.influxdb.client.InfluxDBClient;
import com.marvin.camt.model.book_entry.BookingEntryDTO;
import com.marvin.camt.model.book_entry.CreditDebitCodeDTO;
import com.marvin.camt.parser.StatementNames;
import com.marvin.common.costs.MonthlyCostDTO;
import com.marvin.costs.entity.MonthlyCostEntity;
import com.marvin.costs.infrastructure.MonthlyCostBlockedIbansEnv;
import com.marvin.costs.infrastructure.SalaryImportIbansEnv;
import com.marvin.costs.infrastructure.SpecialCostBlockedIbansEnv;
import com.marvin.costs.repository.DailyCostRepository;
import com.marvin.costs.repository.MonthlyCostRepository;
import com.marvin.costs.repository.SalaryRepository;
import com.marvin.influxdb.costs.daily.service.DailyCostImport;
import com.marvin.influxdb.costs.monthly.service.MonthlyCostImport;
import com.marvin.influxdb.costs.salary.service.SalaryImport;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import reactor.core.publisher.Flux;

/** Account numbers, amounts and booking details must not reach the log. */
@ExtendWith(OutputCaptureExtension.class)
class FinancialDataLoggingTest {

    private static final String IBAN = "DE00123456780000000001";
    private static final BigDecimal AMOUNT = new BigDecimal("1234.56");
    private static final LocalDate MONTH = LocalDate.of(2026, 5, 1);

    @Test
    void configuredIbansAreOnlyCounted(CapturedOutput output) {
        new SalaryImportIbansEnv(IBAN);
        new MonthlyCostBlockedIbansEnv(IBAN);
        new SpecialCostBlockedIbansEnv(IBAN);

        assertThat(output).contains("1 configured").doesNotContain(IBAN);
    }

    @Test
    void importMessagesNameOnlyThePeriod() {
        final InfluxDBClient influx = mock(InfluxDBClient.class, RETURNS_DEEP_STUBS);
        final Flux<BookingEntryDTO> debit = Flux.just(booking(CreditDebitCodeDTO.DBIT));

        final List<String> messages = Flux.concat(
                new MonthlyCostImportService(Set::of, mock(MonthlyCostRepository.class), new MonthlyCostImport(influx))
                        .importMonthlyCost(debit),
                new SalaryImportService(() -> Set.of(IBAN), mock(SalaryRepository.class), new SalaryImport(influx))
                        .importSalary(Flux.just(booking(CreditDebitCodeDTO.CRDT))),
                new SpecialCostImportService(50, Set::of, null, mock(SpecialCostImportService.class))
                        .importSpecialCost(debit),
                new DailyCostImportService(mock(DailyCostRepository.class), new DailyCostImport(influx),
                        mock(DailyCostImportService.class)).importDailyCost(debit)
        ).collectList().block();

        assertThat(messages).hasSize(4).allSatisfy(message ->
                assertThat(message).contains("2026-05").doesNotContain("1234.56", "REWE", IBAN));
    }

    @Test
    void updatedAmountsAreNotLogged(CapturedOutput output) {
        final MonthlyCostRepository repository = mock(MonthlyCostRepository.class);
        when(repository.findByCostDate(any())).thenReturn(Optional.of(new MonthlyCostEntity(MONTH, BigDecimal.TEN)));

        new MonthlyCostImportService(Set::of, repository,
                new MonthlyCostImport(mock(InfluxDBClient.class, RETURNS_DEEP_STUBS)))
                .importData(null, new MonthlyCostDTO(MONTH, AMOUNT));

        assertThat(output).contains("Updated value of 2026-05-01", "Successfully imported").doesNotContain("1234.56");
    }

    @Test
    void statementNamesKeepTheDateButNotTheAccount() {
        assertThat(StatementNames.mask("20260501-20260531-1234567890-camt52v8Booked.ZIP"))
                .isEqualTo("20260501-20260531-***-camt52v8Booked.ZIP");
        assertThat(StatementNames.mask(IBAN + ".zip")).isEqualTo("***.zip");
    }

    private static BookingEntryDTO booking(CreditDebitCodeDTO code) {
        return new BookingEntryDTO(code, "Kauf", AMOUNT, MONTH, MONTH, "Payer", IBAN, "REWE Markt", IBAN, "info");
    }
}
