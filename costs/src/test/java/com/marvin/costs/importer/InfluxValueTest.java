package com.marvin.costs.importer;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.marvin.common.costs.DailyCostDTO;
import com.marvin.common.costs.MonthlyCostDTO;
import com.marvin.common.costs.SalaryDTO;
import com.marvin.costs.entity.DailyCostEntity;
import com.marvin.costs.entity.MonthlyCostEntity;
import com.marvin.costs.entity.SalaryEntity;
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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** InfluxDB must show what PostgreSQL holds. */
@ExtendWith(MockitoExtension.class)
class InfluxValueTest {

    private static final LocalDate DAY = LocalDate.of(2026, 3, 1);
    private static final BigDecimal KEPT = new BigDecimal("100.00");
    private static final BigDecimal SMALLER = new BigDecimal("40.00");

    @Mock
    private DailyCostRepository dailyRepository;
    @Mock
    private MonthlyCostRepository monthlyRepository;
    @Mock
    private SalaryRepository salaryRepository;
    @Mock
    private DailyCostImport dailyInflux;
    @Mock
    private MonthlyCostImport monthlyInflux;
    @Mock
    private SalaryImport salaryInflux;

    @AfterEach
    void endTransaction() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void dailyCostSendsThePersistedRow() {
        when(dailyRepository.findByCostDateOrderByValueDesc(DAY))
                .thenReturn(List.of(new DailyCostEntity(DAY, KEPT, "|REWE|LIDL")));

        new DailyCostImportService(dailyRepository, dailyInflux, null)
                .importData(null, new DailyCostDTO(DAY, SMALLER, "|REWE"));

        verify(dailyInflux).importCost(new DailyCostDTO(DAY, KEPT, "|REWE|LIDL"));
    }

    @Test
    void monthlyCostSendsThePersistedValue() {
        when(monthlyRepository.findByCostDate(DAY)).thenReturn(Optional.of(new MonthlyCostEntity(DAY, KEPT)));

        new MonthlyCostImportService(Set::of, monthlyRepository, monthlyInflux)
                .importData(null, new MonthlyCostDTO(DAY, SMALLER));

        verify(monthlyInflux).importCost(new MonthlyCostDTO(DAY, KEPT));
    }

    @Test
    void salarySendsThePersistedValue() {
        when(salaryRepository.findBySalaryDate(DAY)).thenReturn(Optional.of(new SalaryEntity(DAY, KEPT)));

        new SalaryImportService(Set::of, salaryRepository, salaryInflux).importData(null, new SalaryDTO(DAY, SMALLER));

        verify(salaryInflux).importCost(new SalaryDTO(DAY, KEPT));
    }

    @Test
    void influxIsWrittenOnlyAfterTheCommit() {
        TransactionSynchronizationManager.initSynchronization();

        new MonthlyCostImportService(Set::of, monthlyRepository, monthlyInflux)
                .importData(null, new MonthlyCostDTO(DAY, KEPT));

        verifyNoInteractions(monthlyInflux);
        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        verify(monthlyInflux).importCost(new MonthlyCostDTO(DAY, KEPT));
    }
}
