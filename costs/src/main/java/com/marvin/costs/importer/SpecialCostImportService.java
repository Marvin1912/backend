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
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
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
                .collect(Collectors.groupingBy(BookingEntryDTO::firstOfMonth, TreeMap::new, Collectors.toList()))
                .flatMapIterable(Map::entrySet)
                .map(month -> new SpecialCostDTO(month.getKey(), month.getValue().stream()
                        .map(bookingEntry -> new SpecialCostEntryDTO(
                                bookingEntry.entryInfo() + " - " + bookingEntry.creditName(),
                                bookingEntry.amount(),
                                bookingEntry.additionalInfo()))
                        .toList()))
                .doOnNext(config -> selfReference.importData(null, config))
                .map(specialCost -> "Processed special costs for " + specialCost.costDate() + "!");
    }

    @Override
    @Transactional
    public void importData(InfluxWriteConfig config, SpecialCostDTO specialCost) {
        final List<SpecialCostEntryEntity> persisted =
                specialCostEntryRepository.findBySpecialCostCostDate(specialCost.costDate());

        // Counted, not only looked up: two equal purchases are two entries
        final Map<EntryKey, Integer> unmatched = new HashMap<>();
        persisted.forEach(entry -> unmatched.merge(
                EntryKey.of(entry.getDescription(), entry.getValue()), 1, Integer::sum));

        final List<SpecialCostEntryDTO> newEntries = new ArrayList<>();
        for (final SpecialCostEntryDTO entry : specialCost.entries()) {
            final EntryKey key = EntryKey.of(entry.description(), entry.value());
            if (unmatched.getOrDefault(key, 0) > 0) {
                unmatched.merge(key, -1, Integer::sum);
            } else {
                newEntries.add(entry);
            }
        }
        if (newEntries.isEmpty()) {
            return;
        }

        final SpecialCostEntity specialCostEntity;
        if (persisted.isEmpty()) {
            specialCostEntity = new SpecialCostEntity();
            specialCostEntity.setCostDate(specialCost.costDate());
        } else {
            specialCostEntity = persisted.get(0).getSpecialCost();
        }
        newEntries.forEach(entry -> createAndPersist(specialCostEntity, entry));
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

    /**
     * What makes two entries of a month the same.
     *
     * @param description the description
     * @param value       the amount, rounded as the database stores it
     */
    private record EntryKey(String description, BigDecimal value) {

        static EntryKey of(String description, BigDecimal value) {
            return new EntryKey(description, value.setScale(2, RoundingMode.HALF_UP));
        }
    }

}
