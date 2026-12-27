package com.marvin.costs.service;

import com.marvin.camt.model.balance.AccountBalanceDTO;
import com.marvin.camt.model.book_entry.BookingEntryDTO;
import com.marvin.costs.entity.AccountBalanceEntity;
import com.marvin.costs.entity.BookingEntity;
import com.marvin.costs.importer.DailyCostImportService;
import com.marvin.costs.importer.MonthlyCostImportService;
import com.marvin.costs.importer.SalaryImportService;
import com.marvin.costs.importer.SpecialCostImportService;
import com.marvin.costs.repository.AccountBalanceRepository;
import com.marvin.costs.repository.BookingRepository;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;

/** Stores the bookings of a bank statement file and updates the costs of the months it touches. */
@Service
public class BookingImportService {

    private static final Logger LOGGER = LoggerFactory.getLogger(BookingImportService.class);

    private final BookingRepository bookingRepository;
    private final AccountBalanceRepository accountBalanceRepository;
    private final MonthlyCostImportService monthlyCostImportService;
    private final SpecialCostImportService specialCostImportService;
    private final SalaryImportService salaryImportService;
    private final DailyCostImportService dailyCostImportService;

    /**
     * Constructs a new {@code BookingImportService}.
     *
     * @param bookingRepository        the repository of the imported bookings
     * @param accountBalanceRepository the repository of the account balances
     * @param monthlyCostImportService the monthly cost import service
     * @param specialCostImportService the special cost import service
     * @param salaryImportService      the salary import service
     * @param dailyCostImportService   the daily cost import service
     */
    public BookingImportService(
            BookingRepository bookingRepository,
            AccountBalanceRepository accountBalanceRepository,
            MonthlyCostImportService monthlyCostImportService,
            SpecialCostImportService specialCostImportService,
            SalaryImportService salaryImportService,
            DailyCostImportService dailyCostImportService
    ) {
        this.bookingRepository = bookingRepository;
        this.accountBalanceRepository = accountBalanceRepository;
        this.monthlyCostImportService = monthlyCostImportService;
        this.specialCostImportService = specialCostImportService;
        this.salaryImportService = salaryImportService;
        this.dailyCostImportService = dailyCostImportService;
    }

    /**
     * Imports the bookings and account balances of one file, completely or not at all.
     *
     * @param documents the bookings of each statement document of the file
     * @param balances  the closing balances of the file; they replace stored ones of the same account and day
     */
    @Transactional
    public void importStatements(List<List<BookingEntryDTO>> documents, List<AccountBalanceDTO> balances) {
        balances.forEach(this::store);
        importStatements(documents);
    }

    /**
     * Imports the bookings of one file, completely or not at all. New bookings are stored, then the costs are calculated
     * from all known bookings of the affected months.
     *
     * @param documents the bookings of each statement document of the file
     */
    @Transactional
    public void importStatements(List<List<BookingEntryDTO>> documents) {
        final Map<String, BookingEntryDTO> bookings = BookingKeys.assign(documents);
        store(bookings);

        final Set<YearMonth> months = bookings.values().stream()
                .map(booking -> YearMonth.from(booking.bookingDate()))
                .collect(Collectors.toCollection(TreeSet::new));
        final Flux<BookingEntryDTO> known = Flux.fromIterable(months.stream()
                .flatMap(month -> bookingRepository
                        .findByBookingDateBetweenOrderByBookingDateAscIdAsc(month.atDay(1), month.atEndOfMonth())
                        .stream())
                .map(BookingEntity::toDto)
                .toList());

        // Everything runs on this thread, so that the importers take part in the transaction
        monthlyCostImportService.importMonthlyCost(known).doOnNext(LOGGER::info).blockLast();
        specialCostImportService.importSpecialCost(known).doOnNext(LOGGER::info).blockLast();
        salaryImportService.importSalary(known).doOnNext(LOGGER::info).blockLast();
        dailyCostImportService.importDailyCost(known).doOnNext(LOGGER::info).blockLast();
    }

    private void store(AccountBalanceDTO balance) {
        final AccountBalanceEntity entity = accountBalanceRepository
                .findByAccountIdAndBalanceDate(balance.accountId(), balance.balanceDate())
                .orElseGet(() -> new AccountBalanceEntity(balance.accountId(), balance.balanceDate()));
        entity.setBalance(balance.amount(), balance.currency());
        accountBalanceRepository.save(entity);
    }

    private void store(Map<String, BookingEntryDTO> bookings) {
        final Set<String> stored = bookingRepository.findByBookingKeyIn(bookings.keySet()).stream()
                .map(BookingEntity::getBookingKey)
                .collect(Collectors.toSet());
        bookingRepository.saveAll(bookings.entrySet().stream()
                .filter(booking -> !stored.contains(booking.getKey()))
                .map(booking -> BookingEntity.of(booking.getKey(), booking.getValue()))
                .toList());
    }
}
