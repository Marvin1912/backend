package com.marvin.costs.importer;

import com.marvin.camt.model.book_entry.BookingEntryDTO;
import com.marvin.camt.model.book_entry.CreditDebitCodeDTO;
import com.marvin.common.costs.SpecialCostDTO;
import com.marvin.common.costs.SpecialCostEntryDTO;
import com.marvin.costs.infrastructure.Ibans;
import com.marvin.costs.repository.SpecialCostEntryRepository;
import com.marvin.costs.service.ImportService;
import com.marvin.costs.entity.SpecialCostEntity;
import com.marvin.costs.entity.SpecialCostEntryEntity;
import com.marvin.influxdb.core.InfluxWriteConfig;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;

/** Service that imports special cost data from CAMT booking entries and JSON files. */
@Component
public class SpecialCostImportService implements ImportService<SpecialCostDTO> {

    private final BigDecimal costLimit;
    private final Ibans specialCostBlockedIbans;
    private final SpecialCostEntryRepository specialCostEntryRepository;
    private final SpecialCostImportService selfReference;

    /**
     * Constructs a new {@code SpecialCostImportService}.
     *
     * @param costLimit                   the minimum amount threshold for special costs
     * @param specialCostBlockedIbans     the blocked IBANs provider for special costs
     * @param specialCostEntryRepository  the repository for special cost entry entities
     * @param selfReference               self-reference for transactional proxy (lazy)
     */
    public SpecialCostImportService(
            @Value("${camt.import.costs.special.limit:50}") int costLimit,
            Ibans specialCostBlockedIbans,
            SpecialCostEntryRepository specialCostEntryRepository,
            @Lazy SpecialCostImportService selfReference
    ) {
        this.costLimit = BigDecimal.valueOf(costLimit);
        this.specialCostBlockedIbans = specialCostBlockedIbans;
        this.specialCostEntryRepository = specialCostEntryRepository;
        this.selfReference = selfReference;
    }

    /**
     * Imports special costs from a stream of booking entries by filtering and grouping by month.
     *
     * @param bookEntryStream the stream of booking entries to process
     * @return a flux of status messages for each processed special cost
     */
    public Flux<String> importSpecialCost(Flux<BookingEntryDTO> bookEntryStream) {
        return bookEntryStream
                .filter(dto ->
                        dto.creditDebitCode() == CreditDebitCodeDTO.DBIT
                                && !specialCostBlockedIbans.getIbans().contains(dto.creditIban())
                                && costLimit.compareTo(dto.amount()) <= 0
                )
                .groupBy(BookingEntryDTO::firstOfMonth)
                .concatMap(group -> group
                        .reduce(
                                new SpecialCostDTO(group.key(), new ArrayList<>()),
                                (specialCost, bookingEntry) -> {
                                    specialCost.entries()
                                            .add(new SpecialCostEntryDTO(
                                                    bookingEntry.entryInfo() + " - "
                                                            + bookingEntry.creditName(),
                                                    bookingEntry.amount(),
                                                    bookingEntry.additionalInfo()
                                            ));
                                    return specialCost;
                                }
                        )
                )
                .doOnNext(config -> selfReference.importData(null, config))
                .map(specialCost -> "Processed special costs for " + specialCost.costDate() + "!");
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void importData(InfluxWriteConfig config, SpecialCostDTO specialCost) {
        final List<SpecialCostEntryEntity> specialCostEntryEntities =
                specialCostEntryRepository.findBySpecialCostCostDate(specialCost.costDate());

        if (specialCostEntryEntities.isEmpty()) {
            createAndPersistNewEntries(specialCost);
            return;
        }

        final List<SpecialCostEntryDTO> newEntries = specialCost.entries();
        if (specialCostEntryEntities.size() < newEntries.size()) {
            createAndPersistNewEntries(specialCost, specialCostEntryEntities);
        }
    }

    private void createAndPersistNewEntries(SpecialCostDTO specialCost) {
        final SpecialCostEntity specialCostEntity = new SpecialCostEntity();
        specialCostEntity.setCostDate(specialCost.costDate());

        for (SpecialCostEntryDTO newEntry : specialCost.entries()) {
            createAndPersist(specialCostEntity, newEntry);
        }
    }

    private void createAndPersistNewEntries(SpecialCostDTO specialCost,
            List<SpecialCostEntryEntity> existingEntities) {

        for (SpecialCostEntryDTO newEntry : specialCost.entries()) {
            boolean isDuplicate = false;

            for (SpecialCostEntryEntity specialCostEntryEntity : existingEntities) {
                if (newEntry.description().equals(specialCostEntryEntity.getDescription())) {
                    isDuplicate = true;
                    break;
                }
            }

            if (!isDuplicate) {
                createAndPersist(existingEntities.get(0).getSpecialCost(), newEntry);
            }
        }
    }

    private void createAndPersist(SpecialCostEntity specialCostEntity,
            SpecialCostEntryDTO newEntry) {
        final String additionalInfo = Optional.ofNullable(newEntry.additionalInfo()).orElse("n/a");

        final SpecialCostEntryEntity specialCostEntryEntity = new SpecialCostEntryEntity();
        specialCostEntryEntity.setDescription(newEntry.description());
        specialCostEntryEntity.setAdditionalInfo(additionalInfo);
        specialCostEntryEntity.setValue(newEntry.value());
        specialCostEntryEntity.setSpecialCost(specialCostEntity);

        specialCostEntryRepository.save(specialCostEntryEntity);
    }

}
