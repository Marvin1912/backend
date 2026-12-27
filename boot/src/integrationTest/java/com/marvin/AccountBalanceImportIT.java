package com.marvin;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.web.reactive.function.BodyInserters;

/** Account balances of imported bank statements. All names, amounts and IBANs are invented. */
class AccountBalanceImportIT extends AbstractIntegrationTest {

    private static final LocalDate DAY = LocalDate.of(2031, 11, 28);

    @Value("${camt.import.file.in}")
    private Path directoryIn;

    @Value("${camt.import.file.done}")
    private Path directoryDone;

    @BeforeEach
    void emptyTables() {
        truncateDataTables();
    }

    @Test
    void aStatementWithoutBookingsStoresItsBalance() throws Exception {
        importInto(directoryDone, zip(statement(balance("CLBD", "2500.00"))));

        assertBalance("2500.00");
        assertThat(count("finance.booking")).isZero();
    }

    @Test
    void importingADayAgainReplacesItsBalance() throws Exception {
        importInto(directoryDone, zip(statement(balance("CLBD", "2500.00"))));
        importInto(directoryDone, zip(statement(balance("CLBD", "2400.00"))));

        assertBalance("2400.00");
    }

    @Test
    void aFileWhichCannotBeStoredCompletelyStoresNoBalance() throws Exception {
        // the amount is too large for the daily cost column
        importInto(directoryIn.resolve("error"),
                zip(statement(balance("CLBD", "2500.00") + debit("100000.00", "REWE"))));

        assertThat(count("finance.account_balance")).isZero();
        assertThat(count("finance.booking")).isZero();
    }

    @Test
    void aStatementWithoutClosingBalanceStillImportsItsBookings() throws Exception {
        importInto(directoryDone, zip(statement(balance("OPBD", "2500.00") + debit("12.00", "Kiosk"))));

        assertThat(count("finance.account_balance")).isZero();
        assertThat(count("finance.booking")).isEqualTo(1);
    }

    @Test
    void theAnalysisStoresNoBalance() throws Exception {
        final MultipartBodyBuilder body = new MultipartBodyBuilder();
        body.part("file", zip(statement(balance("CLBD", "2500.00") + debit("12.00", "Kiosk"))))
                .filename("statement.zip").contentType(MediaType.APPLICATION_OCTET_STREAM);

        webTestClient.post().uri("/camt-entries").body(BodyInserters.fromMultipartData(body.build()))
                .exchange().expectStatus().isOk();

        assertThat(count("finance.account_balance")).isZero();
    }

    private void assertBalance(final String expected) {
        assertThat(jdbcTemplate.queryForList("SELECT amount FROM finance.account_balance WHERE balance_date = ?",
                BigDecimal.class, DAY))
                .singleElement().satisfies(amount -> assertThat(amount).isEqualByComparingTo(expected));
    }

    private long count(final String table) {
        return jdbcTemplate.queryForObject("SELECT count(*) FROM " + table, Long.class);
    }

    private void importInto(final Path expectedDirectory, final byte[] content) throws Exception {
        final String name = "balance-" + UUID.randomUUID().toString().substring(0, 8) + ".zip";
        final Path temporary = directoryIn.resolve("." + name);
        Files.write(temporary, content);
        Files.move(temporary, directoryIn.resolve(name));

        final long deadline = System.nanoTime() + Duration.ofSeconds(30).toNanos();
        while (!Files.exists(expectedDirectory.resolve(name))) {
            assertThat(System.nanoTime()).as("file handled in time").isLessThan(deadline);
            Thread.sleep(100);
        }
    }

    private static String balance(final String code, final String amount) {
        return "<Bal><Tp><CdOrPrtry><Cd>" + code + "</Cd></CdOrPrtry></Tp><Amt Ccy=\"EUR\">" + amount
                + "</Amt><CdtDbtInd>CRDT</CdtDbtInd><Dt><Dt>" + DAY + "</Dt></Dt></Bal>";
    }

    private static String debit(final String amount, final String recipient) {
        return "<Ntry><Amt Ccy=\"EUR\">" + amount + "</Amt><CdtDbtInd>DBIT</CdtDbtInd><Sts><Cd>BOOK</Cd></Sts>"
                + "<BookgDt><Dt>" + DAY + "</Dt></BookgDt><AcctSvcrRef>B-1</AcctSvcrRef>"
                + "<NtryDtls><TxDtls><Amt Ccy=\"EUR\">" + amount + "</Amt><RltdPties>"
                + "<Dbtr><Pty><Nm>Erika Muster</Nm></Pty></Dbtr><Cdtr><Pty><Nm>" + recipient + "</Nm></Pty></Cdtr>"
                + "</RltdPties></TxDtls></NtryDtls><AddtlNtryInf>Kartenzahlung</AddtlNtryInf></Ntry>";
    }

    private static String statement(final String content) {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<Document xmlns=\"urn:iso:std:iso:20022:tech:xsd:camt.052.001.08\"><BkToCstmrAcctRpt><Rpt>"
                + "<Acct><Id><IBAN>DE00000000000000000001</IBAN></Id></Acct>"
                + content + "</Rpt></BkToCstmrAcctRpt></Document>";
    }

    private static byte[] zip(final String statement) throws IOException {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            zip.putNextEntry(new ZipEntry("day.xml"));
            zip.write(statement.getBytes(StandardCharsets.UTF_8));
        }
        return bytes.toByteArray();
    }
}
