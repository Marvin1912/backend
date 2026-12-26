package com.marvin.costs.importer;

import com.marvin.camt.model.book_entry.BookingEntryDTO;
import com.marvin.camt.model.book_entry.CreditDebitCodeDTO;
import com.marvin.common.costs.SalaryDTO;
import com.marvin.costs.infrastructure.Ibans;
import com.marvin.costs.repository.SalaryRepository;
import com.marvin.costs.service.ImportService;
import com.marvin.costs.entity.SalaryEntity;
import com.marvin.influxdb.core.InfluxWriteConfig;
import com.marvin.influxdb.costs.salary.service.SalaryImport;
import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

/** Service that imports salary data from CAMT booking entries and JSON files. */
@Component
public class SalaryImportService implements ImportService<SalaryDTO> {

    private static final Logger LOGGER = LoggerFactory.getLogger(SalaryImportService.class);

    private final Ibans salaryImportIbans;
    private final SalaryRepository salaryRepository;
    private final SalaryImport salaryImport;

    /**
     * Constructs a new {@code SalaryImportService}.
     *
     * @param salaryImportIbans the IBANs provider for salary imports
     * @param salaryRepository  the repository for salary entities
     * @param salaryImport      the InfluxDB salary import service
     */
    public SalaryImportService(
            Ibans salaryImportIbans,
            SalaryRepository salaryRepository,
            SalaryImport salaryImport
    ) {
        this.salaryImportIbans = salaryImportIbans;
        this.salaryRepository = salaryRepository;
        this.salaryImport = salaryImport;
    }

    /**
     * Imports salaries from a stream of booking entries by filtering credit transactions.
     *
     * @param bookEntryStream the stream of booking entries to process
     * @return a flux of status messages for each processed salary
     */
    public Flux<String> importSalary(Flux<BookingEntryDTO> bookEntryStream) {
        return bookEntryStream
                .filter(dto ->
                        dto.creditDebitCode() == CreditDebitCodeDTO.CRDT
                                && salaryImportIbans.getIbans().contains(dto.debitIban())
                )
                .collect(Collectors.groupingBy(BookingEntryDTO::firstOfMonth, TreeMap::new,
                        Collectors.reducing(BigDecimal.ZERO, BookingEntryDTO::amount, BigDecimal::add)))
                .flatMapIterable(Map::entrySet)
                .map(month -> new SalaryDTO(month.getKey(), month.getValue()))
                .doOnNext(config -> importData(null, config))
                .map(salary -> "Processed salary for " + salary.salaryDate() + "!");
    }

    @Override
    public void importData(InfluxWriteConfig config, SalaryDTO salary) {
        final Optional<SalaryEntity> persistedState = salaryRepository.findBySalaryDate(
                salary.salaryDate());
        BigDecimal value = salary.value();
        if (persistedState.isEmpty()) {
            salaryRepository.save(new SalaryEntity(salary.salaryDate(), value));
        } else {
            final SalaryEntity entity = persistedState.get();
            if (value.compareTo(entity.getValue()) > 0) {
                LOGGER.info("Updated value of {}!", entity.getSalaryDate());
                entity.setValue(value);
                salaryRepository.save(entity);
            } else {
                value = entity.getValue();
            }
        }
        final SalaryDTO persisted = new SalaryDTO(salary.salaryDate(), value);
        AfterCommit.run(() -> salaryImport.importCost(persisted));
    }

}
