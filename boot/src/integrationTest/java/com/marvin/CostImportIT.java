package com.marvin;

import static org.assertj.core.api.Assertions.assertThat;

import com.influxdb.client.InfluxDBClient;
import com.influxdb.query.FluxRecord;
import com.influxdb.query.FluxTable;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.web.reactive.function.BodyInserters;

/** Import of bank statements through the running application. All names, amounts and IBANs are invented. */
class CostImportIT extends AbstractIntegrationTest {

    private static final String EMPLOYER_IBAN = "DE00000000000000000099";

    @Autowired
    private InfluxDBClient influxDBClient;

    @Value("${camt.import.file.in}")
    private Path directoryIn;

    @Value("${camt.import.file.done}")
    private Path directoryDone;

    @BeforeEach
    void emptyTables() {
        truncateDataTables();
    }

    @Test
    void partialStatementsSumUpAndReimportsChangeNothing() {
        final LocalDate first = LocalDate.of(2031, 1, 5);
        final LocalDate second = LocalDate.of(2031, 1, 20);
        final byte[] firstHalf = zip(statement(debit("P-1", first, "800.00", "Wohnbau")));
        final byte[] secondHalf = zip(statement(debit("P-2", second, "500.00", "Stadtwerke")));

        importSuccessfully(firstHalf);
        importSuccessfully(secondHalf);
        assertMonthlyCost(first, "1300.00");

        importSuccessfully(firstHalf);
        importSuccessfully(zip(statement(debit("P-1", first, "800.00", "Wohnbau")),
                statement(debit("P-2", second, "500.00", "Stadtwerke"))));

        assertMonthlyCost(first, "1300.00");
        assertThat(count("finance.booking")).isEqualTo(2);
        assertThat(count("finance.special_cost_entry")).isEqualTo(2);
    }

    @Test
    void salariesOfAMonthAreAddedUp() {
        final LocalDate day = LocalDate.of(2031, 2, 10);
        final byte[] statements = zip(statement(salary("S-1", day, "2000.00"), salary("S-2", day.plusDays(1), "300.00")));

        importSuccessfully(statements);
        importSuccessfully(statements);
        assertSalary(day, "2300.00");

        importSuccessfully(zip(statement(salary("S-3", day.plusDays(2), "100.00"))));
        assertSalary(day, "2400.00");
    }

    @Test
    void theSameDayTwiceGivesOneRow() {
        final LocalDate day = LocalDate.of(2031, 3, 3);

        importSuccessfully(zip(statement(debit("D-1", day, "10.00", "REWE"))));
        importSuccessfully(zip(statement(debit("D-1", day, "10.00", "REWE"), debit("D-2", day, "7.50", "EDEKA"))));

        final List<Map<String, Object>> rows = dailyRows(day);
        assertThat(rows).hasSize(1);
        assertThat((BigDecimal) rows.get(0).get("value")).isEqualByComparingTo("17.50");
        assertThat((String) rows.get(0).get("description")).contains("REWE", "EDEKA");
        assertInflux("daily", day, "17.50");
    }

    @Test
    void existingDuplicateRowsOfADayDoNotBreakTheImport() {
        final LocalDate day = LocalDate.of(2031, 3, 10);
        insertDaily(day, "3.00");
        insertDaily(day, "5.00");

        importSuccessfully(zip(statement(debit("D-3", day, "9.00", "REWE"))));

        assertThat(dailyRows(day)).extracting(row -> row.get("value").toString()).containsExactlyInAnyOrder("3.00", "9.00");
        assertInflux("daily", day, "9.00");
    }

    @Test
    void specialCostsOfLaterStatementsAreAdded() {
        final LocalDate day = LocalDate.of(2031, 4, 2);

        importSuccessfully(zip(statement(debit("C-1", day, "60.00", "Baumarkt"), debit("C-2", day, "70.00", "Optiker"),
                debit("C-3", day, "80.00", "Werkstatt"))));
        importSuccessfully(zip(statement(debit("C-4", day.plusDays(20), "90.00", "Zahnarzt"),
                debit("C-5", day.plusDays(20), "65.00", "Baumarkt"))));
        assertThat(count("finance.special_cost_entry")).isEqualTo(5);

        // the same text and amount once more is another purchase
        importSuccessfully(zip(statement(debit("C-6", day.plusDays(21), "60.00", "Baumarkt"))));

        assertThat(count("finance.special_cost_entry")).isEqualTo(6);
        assertThat(count("finance.special_cost")).isEqualTo(1);
    }

    @Test
    void anAggregateWithoutKnownBookingsIsNeverLowered() {
        final LocalDate day = LocalDate.of(2031, 5, 8);
        jdbcTemplate.update("INSERT INTO finance.monthly_cost (cost_date, value, creation_date, last_modified) "
                + "VALUES (?, 5000.00, now(), now())", day.withDayOfMonth(1));

        importSuccessfully(zip(statement(debit("L-1", day, "40.00", "Kiosk"))));

        assertMonthlyCost(day, "5000.00");
    }

    @Test
    void aFileWhichCannotBeStoredCompletelyStoresNothing() throws IOException {
        final LocalDate day = LocalDate.of(2031, 10, 6);
        final String name = fileName();

        // the second amount is too large for the daily cost column, which is written last
        Files.write(directoryIn.resolve(name), zip(statement(debit("R-1", day, "60.00", "Baumarkt"),
                debit("R-2", day.plusDays(1), "100000.00", "REWE"))));

        waitFor(() -> Files.exists(directoryIn.resolve("error").resolve(name)));
        assertThat(count("finance.booking")).isZero();
        assertThat(count("finance.monthly_cost")).isZero();
        assertThat(count("finance.special_cost_entry")).isZero();
        assertThat(count("finance.daily_cost")).isZero();
    }

    @Test
    void analysisShowsABookingWithoutRecipientName() {
        final String entry = entry("A-1", LocalDate.of(2031, 6, 1), "DBIT", "12.00",
                "<Dbtr><Pty><Nm>Erika Muster</Nm></Pty></Dbtr>");

        webTestClient.post()
                .uri("/camt-entries")
                .body(multipart(zip(statement(entry))))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.bookingsPerMonth[0].usualBookings[0].creditName").isEqualTo("n/a")
                .jsonPath("$.bookingsPerMonth[0].usualBookings[0].bankReference").doesNotExist();
    }

    @Test
    void aSlowlyWrittenFileIsImportedOnceItIsComplete() throws IOException, InterruptedException {
        final LocalDate day = LocalDate.of(2031, 7, 4);
        final byte[] content = zip(statement(debit("W-1", day, "11.00", "Kiosk")),
                statement(debit("W-2", day, "22.00", "Imbiss")));
        final String name = fileName();
        final Path file = directoryIn.resolve(name);
        final int chunk = content.length / 6 + 1;

        // takes longer than the stable interval of one second, with shorter pauses
        for (int from = 0; from < content.length; from += chunk) {
            Files.write(file, Arrays.copyOfRange(content, from, Math.min(from + chunk, content.length)),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            Thread.sleep(400);
        }

        waitFor(() -> Files.exists(directoryDone.resolve(name)));
        assertMonthlyCost(day, "33.00");
    }

    @Test
    void aBrokenFileGoesToErrorAndTheNextOneIsStillImported() throws IOException {
        final LocalDate day = LocalDate.of(2031, 8, 4);
        final byte[] complete = zip(statement(debit("E-1", day, "15.00", "Kiosk")),
                statement(debit("E-2", day, "16.00", "Imbiss")));
        final String broken = fileName();
        Files.write(directoryIn.resolve(broken), Arrays.copyOf(complete, complete.length / 2));

        waitFor(() -> Files.exists(directoryIn.resolve("error").resolve(broken)));
        assertThat(directoryDone.resolve(broken)).doesNotExist();
        assertThat(count("finance.booking")).isZero();

        importSuccessfully(complete);
        assertMonthlyCost(day, "31.00");
    }

    @Test
    void anUploadedFileIsImportedAndShownInInflux() {
        final LocalDate day = LocalDate.of(2031, 9, 12);
        final String name = fileName();

        webTestClient.post()
                .uri("/camt-entries/import")
                .body(multipart(name, zip(statement(debit("U-1", day, "45.00", "LIDL"), salary("U-2", day, "1500.00")))))
                .exchange()
                .expectStatus().isAccepted();

        waitFor(() -> Files.exists(directoryDone.resolve(name)));
        assertMonthlyCost(day, "45.00");
        assertSalary(day, "1500.00");
        assertInflux("daily", day, "45.00");
    }

    private void importSuccessfully(final byte[] content) {
        final String name = fileName();
        try {
            final Path temporary = directoryIn.resolve("." + name);
            Files.write(temporary, content);
            Files.move(temporary, directoryIn.resolve(name));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        waitFor(() -> Files.exists(directoryDone.resolve(name)));
    }

    private static void waitFor(final BooleanSupplier condition) {
        final long deadline = System.nanoTime() + Duration.ofSeconds(30).toNanos();
        while (!condition.getAsBoolean()) {
            assertThat(System.nanoTime()).as("file handled in time").isLessThan(deadline);
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    private static String fileName() {
        return "statement-" + UUID.randomUUID().toString().substring(0, 8) + ".zip";
    }

    private void assertMonthlyCost(final LocalDate day, final String expected) {
        assertThat(jdbcTemplate.queryForList("SELECT value FROM finance.monthly_cost WHERE cost_date = ?",
                BigDecimal.class, day.withDayOfMonth(1)))
                .singleElement().satisfies(value -> assertThat(value).isEqualByComparingTo(expected));
        assertInflux("monthly", day.withDayOfMonth(1), expected);
    }

    private void assertSalary(final LocalDate day, final String expected) {
        assertThat(jdbcTemplate.queryForList("SELECT value FROM finance.salary WHERE salary_date = ?",
                BigDecimal.class, day.withDayOfMonth(1)))
                .singleElement().satisfies(value -> assertThat(value).isEqualByComparingTo(expected));
        assertInflux("salary", day.withDayOfMonth(1), expected);
    }

    private void assertInflux(final String costType, final LocalDate day, final String expected) {
        final String query = "from(bucket: \"costs\") |> range(start: " + day + "T00:00:00Z, stop: " + day.plusDays(1)
                + "T00:00:00Z) |> filter(fn: (r) => r._measurement == \"costs\" and r.costType == \"" + costType + "\")";
        final List<Object> values = influxDBClient.getQueryApi().query(query, "wildfly_domain").stream()
                .map(FluxTable::getRecords)
                .flatMap(List::stream)
                .map(FluxRecord::getValue)
                .collect(Collectors.toList());
        assertThat(values).containsExactly(Double.parseDouble(expected));
    }

    private List<Map<String, Object>> dailyRows(final LocalDate day) {
        return jdbcTemplate.queryForList("SELECT value, description FROM finance.daily_cost WHERE cost_date = ?", day);
    }

    private void insertDaily(final LocalDate day, final String value) {
        jdbcTemplate.update("INSERT INTO finance.daily_cost (cost_date, value, description, creation_date, last_modified) "
                + "VALUES (?, ?, '|REWE', now(), now())", day, new BigDecimal(value));
    }

    private long count(final String table) {
        return jdbcTemplate.queryForObject("SELECT count(*) FROM " + table, Long.class);
    }

    private static BodyInserters.MultipartInserter multipart(final byte[] content) {
        return multipart(fileName(), content);
    }

    private static BodyInserters.MultipartInserter multipart(final String name, final byte[] content) {
        final MultipartBodyBuilder body = new MultipartBodyBuilder();
        body.part("file", content).filename(name).contentType(MediaType.APPLICATION_OCTET_STREAM);
        return BodyInserters.fromMultipartData(body.build());
    }

    private static String debit(final String reference, final LocalDate day, final String amount, final String recipient) {
        return entry(reference, day, "DBIT", amount,
                "<Dbtr><Pty><Nm>Erika Muster</Nm></Pty></Dbtr><Cdtr><Pty><Nm>" + recipient + "</Nm></Pty></Cdtr>");
    }

    private static String salary(final String reference, final LocalDate day, final String amount) {
        return entry(reference, day, "CRDT", amount, "<Dbtr><Pty><Nm>Beispiel GmbH</Nm></Pty></Dbtr><DbtrAcct><Id><IBAN>"
                + EMPLOYER_IBAN + "</IBAN></Id></DbtrAcct><Cdtr><Pty><Nm>Erika Muster</Nm></Pty></Cdtr>");
    }

    private static String entry(final String reference, final LocalDate day, final String code, final String amount,
            final String parties) {
        return "<Ntry><Amt Ccy=\"EUR\">" + amount + "</Amt><CdtDbtInd>" + code + "</CdtDbtInd><Sts><Cd>BOOK</Cd></Sts>"
                + "<BookgDt><Dt>" + day + "</Dt></BookgDt><AcctSvcrRef>" + reference + "</AcctSvcrRef>"
                + "<NtryDtls><TxDtls><Amt Ccy=\"EUR\">" + amount + "</Amt><RltdPties>" + parties
                + "</RltdPties></TxDtls></NtryDtls><AddtlNtryInf>Kartenzahlung</AddtlNtryInf></Ntry>";
    }

    private static String statement(final String... entries) {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<Document xmlns=\"urn:iso:std:iso:20022:tech:xsd:camt.052.001.08\"><BkToCstmrAcctRpt><Rpt>"
                + String.join("", entries) + "</Rpt></BkToCstmrAcctRpt></Document>";
    }

    private static byte[] zip(final String... statements) {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (OutputStream out = bytes; ZipOutputStream zip = new ZipOutputStream(out)) {
            for (int i = 0; i < statements.length; i++) {
                zip.putNextEntry(new ZipEntry("day-" + i + ".xml"));
                zip.write(statements[i].getBytes(StandardCharsets.UTF_8));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return bytes.toByteArray();
    }
}
