package com.marvin.costs.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.marvin.camt.model.balance.AccountBalanceDTO;
import com.marvin.costs.entity.AccountBalanceEntity;
import com.marvin.costs.importer.DailyCostImportService;
import com.marvin.costs.importer.MonthlyCostImportService;
import com.marvin.costs.importer.SalaryImportService;
import com.marvin.costs.importer.SpecialCostImportService;
import com.marvin.costs.repository.AccountBalanceRepository;
import com.marvin.costs.repository.BookingRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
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
class AccountBalanceImportTest {

    private static final String ACCOUNT = "DE00000000000000000001";
    private static final LocalDate DAY = LocalDate.of(2026, 11, 30);

    @Mock
    private BookingRepository bookingRepository;
    @Mock
    private AccountBalanceRepository accountBalanceRepository;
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
    private ArgumentCaptor<AccountBalanceEntity> saved;

    @BeforeEach
    void importersDoNothing() {
        when(monthlyCostImportService.importMonthlyCost(any())).thenReturn(Flux.empty());
        when(specialCostImportService.importSpecialCost(any())).thenReturn(Flux.empty());
        when(salaryImportService.importSalary(any())).thenReturn(Flux.empty());
        when(dailyCostImportService.importDailyCost(any())).thenReturn(Flux.empty());
    }

    @Test
    void storesAnUnknownBalance() {
        when(accountBalanceRepository.findByAccountIdAndBalanceDate(ACCOUNT, DAY)).thenReturn(Optional.empty());

        bookingImportService.importStatements(List.of(), List.of(balance("250.50")));

        verify(accountBalanceRepository).save(saved.capture());
        assertThat(saved.getValue().getAccountId()).isEqualTo(ACCOUNT);
        assertThat(saved.getValue().getBalanceDate()).isEqualTo(DAY);
        assertThat(saved.getValue().getAmount()).isEqualByComparingTo("250.50");
        assertThat(saved.getValue().getCurrency()).isEqualTo("EUR");
    }

    @Test
    void updatesTheBalanceOfAKnownDay() {
        final AccountBalanceEntity known = new AccountBalanceEntity(ACCOUNT, DAY);
        when(accountBalanceRepository.findByAccountIdAndBalanceDate(ACCOUNT, DAY)).thenReturn(Optional.of(known));

        bookingImportService.importStatements(List.of(), List.of(balance("99.00")));

        verify(accountBalanceRepository).save(saved.capture());
        assertThat(saved.getValue()).isSameAs(known);
        assertThat(known.getAmount()).isEqualByComparingTo("99.00");
    }

    private static AccountBalanceDTO balance(String amount) {
        return new AccountBalanceDTO(ACCOUNT, DAY, new BigDecimal(amount), "EUR");
    }
}
