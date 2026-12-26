package com.marvin.costs.importer;

import com.marvin.camt.model.book_entry.BookingEntryDTO;
import com.marvin.common.costs.DailyCostDTO;
import com.marvin.costs.repository.DailyCostRepository;
import com.marvin.costs.service.ImportService;
import com.marvin.costs.entity.DailyCostEntity;
import com.marvin.influxdb.core.InfluxWriteConfig;
import com.marvin.influxdb.costs.daily.service.DailyCostImport;
import java.math.BigDecimal;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;

/** Service that imports daily cost data from CAMT booking entries and JSON files. */
@Component
public class DailyCostImportService implements ImportService<DailyCostDTO> {

    /** Pattern used to identify daily cost bookings by the credit name. */
    public static final Pattern PATTERN = Pattern.compile(
            "(?i).*\\b(edeka|rewe|budni|lidl|lamehr)\\b.*");

    private static final int MAX_DESCRIPTION_LENGTH = 512;
    private static final Logger LOGGER = LoggerFactory.getLogger(DailyCostImportService.class);

    private final DailyCostRepository dailyCostRepository;
    private final DailyCostImport dailyCostImport;
    private final DailyCostImportService dailyCostImportService;

    /**
     * Constructs a new {@code DailyCostImportService}.
     *
     * @param dailyCostRepository    the repository for daily cost entities
     * @param dailyCostImport        the InfluxDB daily cost import service
     * @param dailyCostImportService self-reference for transactional proxy (lazy)
     */
    public DailyCostImportService(
            DailyCostRepository dailyCostRepository,
            DailyCostImport dailyCostImport,
            @Lazy DailyCostImportService dailyCostImportService
    ) {
        this.dailyCostRepository = dailyCostRepository;
        this.dailyCostImport = dailyCostImport;
        this.dailyCostImportService = dailyCostImportService;
    }

    /**
     * Imports daily costs from a stream of booking entries by filtering and aggregating by date.
     *
     * @param bookEntryStream the stream of booking entries to process
     * @return a flux of status messages for each processed daily cost
     */
    public Flux<String> importDailyCost(Flux<BookingEntryDTO> bookEntryStream) {
        return bookEntryStream
                .filter(dto -> PATTERN.matcher(dto.creditName()).matches())
                // Not groupBy: it stalls with more days than the operator buffers hold
                .collect(Collectors.groupingBy(BookingEntryDTO::bookingDate, TreeMap::new, Collectors.toList()))
                .flatMapIterable(Map::entrySet)
                .map(day -> day.getValue().stream()
                        .reduce(
                                new DailyCostDTO(day.getKey(), BigDecimal.ZERO, ""),
                                (dailyCost, bookingEntry) ->
                                        new DailyCostDTO(
                                                dailyCost.costDate(),
                                                dailyCost.value().add(bookingEntry.amount()),
                                                dailyCost.description() + "|"
                                                        + bookingEntry.creditName()
                                        ),
                                (left, right) -> right
                        )
                )
                .doOnNext(config -> dailyCostImportService.importData(null, config))
                .map(dailyCostDTO -> "Processed daily costs for " + dailyCostDTO.costDate() + "!");
    }

    @Override
    @Transactional
    public void importData(InfluxWriteConfig config, DailyCostDTO dailyCost) {
        final DailyCostDTO persisted = persist(dailyCost);
        AfterCommit.run(() -> dailyCostImport.importCost(persisted));
    }

    private DailyCostDTO persist(DailyCostDTO dailyCost) {
        final String description = shorten(dailyCost.description());
        final DailyCostEntity entity = dailyCostRepository
                .findByCostDateOrderByValueDesc(dailyCost.costDate())
                .stream()
                .findFirst()
                .orElse(null);
        if (entity == null) {
            dailyCostRepository.save(new DailyCostEntity(dailyCost.costDate(), dailyCost.value(), description));
            return new DailyCostDTO(dailyCost.costDate(), dailyCost.value(), description);
        }
        if (dailyCost.value().compareTo(entity.getValue()) > 0) {
            LOGGER.info("Updated value of {}!", entity.getCostDate());
            entity.setValue(dailyCost.value());
            entity.setDescription(description);
            dailyCostRepository.save(entity);
        }
        return new DailyCostDTO(dailyCost.costDate(), entity.getValue(), entity.getDescription());
    }

    private static String shorten(String description) {
        return description == null || description.length() <= MAX_DESCRIPTION_LENGTH
                ? description : description.substring(0, MAX_DESCRIPTION_LENGTH);
    }
}
