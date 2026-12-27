package com.marvin.camt.parser;

import static org.assertj.core.api.Assertions.assertThat;

import com.marvin.camt.model.balance.AccountBalanceDTO;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class DocumentUnmarshallerBalanceTest {

    private static final String IBAN = "DE00000000000000000001";
    private static final String ACCOUNT = "<Acct><Id><IBAN>" + IBAN + "</IBAN></Id></Acct>";
    private static final String DATE = "<Dt>2026-11-30</Dt>";
    private static final LocalDate DAY = LocalDate.of(2026, 11, 30);

    @Test
    void takesOnlyTheClosingBalance() throws Exception {
        assertThat(read(ACCOUNT + balance("OPBD", "100.00", "CRDT", DATE) + balance("CLBD", "250.50", "CRDT", DATE)))
                .containsExactly(new AccountBalanceDTO(IBAN, DAY, new BigDecimal("250.50"), "EUR"));
    }

    @Test
    void aDebitBalanceIsNegative() throws Exception {
        assertThat(read(ACCOUNT + balance("CLBD", "20.00", "DBIT", DATE)))
                .containsExactly(new AccountBalanceDTO(IBAN, DAY, new BigDecimal("-20.00"), "EUR"));
    }

    @Test
    void takesTheDayOfADateWithTime() throws Exception {
        assertThat(read(ACCOUNT + balance("CLBD", "20.00", "CRDT", "<DtTm>2026-11-30T23:15:00</DtTm>")))
                .containsExactly(new AccountBalanceDTO(IBAN, DAY, new BigDecimal("20.00"), "EUR"));
    }

    @Test
    void usesTheOtherIdentificationWithoutIban() throws Exception {
        assertThat(read("<Acct><Id><Othr><Id>4711</Id></Othr></Id></Acct>" + balance("CLBD", "20.00", "CRDT", DATE)))
                .containsExactly(new AccountBalanceDTO("4711", DAY, new BigDecimal("20.00"), "EUR"));
    }

    @Test
    void skipsABalanceWithoutAccount() throws Exception {
        assertThat(read(balance("CLBD", "20.00", "CRDT", DATE))).isEmpty();
    }

    @Test
    void findsNothingWithoutClosingBalance() throws Exception {
        assertThat(read(ACCOUNT + balance("OPBD", "100.00", "CRDT", DATE))).isEmpty();
    }

    private static String balance(String code, String amount, String creditDebit, String date) {
        return "<Bal><Tp><CdOrPrtry><Cd>" + code + "</Cd></CdOrPrtry></Tp><Amt Ccy=\"EUR\">" + amount
                + "</Amt><CdtDbtInd>" + creditDebit + "</CdtDbtInd><Dt>" + date + "</Dt></Bal>";
    }

    private static List<AccountBalanceDTO> read(String report) throws Exception {
        final String xml = "<Document xmlns=\"urn:iso:std:iso:20022:tech:xsd:camt.052.001.08\"><BkToCstmrAcctRpt><Rpt>"
                + report + "</Rpt></BkToCstmrAcctRpt></Document>";
        final ByteArrayOutputStream file = new ByteArrayOutputStream();
        file.write(xml.getBytes(StandardCharsets.UTF_8));
        return new DocumentUnmarshaller().readClosingBalances(file);
    }
}
