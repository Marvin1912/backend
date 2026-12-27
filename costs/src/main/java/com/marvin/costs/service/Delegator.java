package com.marvin.costs.service;

import com.marvin.camt.maintenance.DataMaintainer;
import com.marvin.camt.model.balance.AccountBalanceDTO;
import com.marvin.camt.model.book_entry.BookingEntryDTO;
import com.marvin.camt.parser.CamtFileParser;
import com.marvin.camt.parser.DocumentUnmarshaller;
import com.marvin.camt.parser.StatementNames;
import com.marvin.costs.model.event.NewFileEvent;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipFile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

/** Listens for {@link NewFileEvent} and imports the CAMT file. */
@Component
public class Delegator {

    private static final Logger LOGGER = LoggerFactory.getLogger(Delegator.class);

    private final CamtFileParser camtFileParser;
    private final DocumentUnmarshaller documentUnmarshaller;
    private final DataMaintainer maintainer;
    private final BookingImportService bookingImportService;

    /**
     * Constructs a new {@code Delegator}.
     *
     * @param camtFileParser       the CAMT file parser
     * @param documentUnmarshaller the CAMT document unmarshaller
     * @param maintainer           the data maintainer for CAMT entries
     * @param bookingImportService the service which imports the parsed bookings
     */
    public Delegator(
            CamtFileParser camtFileParser,
            DocumentUnmarshaller documentUnmarshaller,
            DataMaintainer maintainer,
            BookingImportService bookingImportService
    ) {
        this.camtFileParser = camtFileParser;
        this.documentUnmarshaller = documentUnmarshaller;
        this.maintainer = maintainer;
        this.bookingImportService = bookingImportService;
    }

    /**
     * Imports a new CAMT file. The whole file is parsed before anything is stored.
     *
     * @param newFileEvent the event containing the path of the new CAMT file
     * @throws Exception if the file cannot be read, parsed or imported
     */
    @EventListener(NewFileEvent.class)
    public void importFile(NewFileEvent newFileEvent) throws Exception {
        LOGGER.info("Processing CAMT file: {}", StatementNames.mask(newFileEvent.path().getFileName()));
        final Statements statements = readStatements(newFileEvent.path());
        bookingImportService.importStatements(statements.bookings(), statements.balances());
    }

    private Statements readStatements(Path path) throws Exception {
        // Reads the central directory, which a truncated file or a file of another type does not have
        new ZipFile(path.toFile()).close();

        final List<List<BookingEntryDTO>> documents = new ArrayList<>();
        final List<AccountBalanceDTO> balances = new ArrayList<>();
        try (InputStream inputStream = Files.newInputStream(path)) {
            for (final var file : camtFileParser.unzipFile(inputStream).toIterable()) {
                documents.add(documentUnmarshaller.unmarshallFile(Flux.just(file))
                        .concatMap(maintainer::maintainData)
                        .collectList()
                        .block());
                balances.addAll(documentUnmarshaller.readClosingBalances(file));
            }
        }
        if (documents.isEmpty()) {
            throw new IOException("The file contains no statement");
        }
        return new Statements(documents, balances);
    }

    /**
     * The content of a file.
     *
     * @param bookings the bookings of each statement document
     * @param balances the closing balances of all documents
     */
    private record Statements(List<List<BookingEntryDTO>> bookings, List<AccountBalanceDTO> balances) {

    }
}
