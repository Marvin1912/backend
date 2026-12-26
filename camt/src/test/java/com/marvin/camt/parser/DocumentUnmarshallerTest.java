package com.marvin.camt.parser;

import static org.assertj.core.api.Assertions.assertThat;

import com.marvin.camt.model.book_entry.BookingEntryDTO;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;

class DocumentUnmarshallerTest {

    private static final String TRANSACTION = "<TxDtls><Amt Ccy=\"EUR\">%s</Amt><RltdPties><Dbtr><Pty><Nm>Erika</Nm></Pty></Dbtr>"
            + "</RltdPties></TxDtls>";

    @Test
    void takesTheBankReferenceOfTheEntry() throws Exception {
        assertThat(parse(entry("<AcctSvcrRef>REF-1</AcctSvcrRef>", transaction("1.00"))))
                .extracting(BookingEntryDTO::bankReference)
                .containsExactly("REF-1");
    }

    @Test
    void makesTheReferenceUniquePerTransactionOfOneEntry() throws Exception {
        assertThat(parse(entry("<AcctSvcrRef>REF-1</AcctSvcrRef>", transaction("1.00") + transaction("2.00"))))
                .extracting(BookingEntryDTO::bankReference)
                .containsExactly("REF-1#1", "REF-1#2");
    }

    @Test
    void leavesTheReferenceEmptyIfTheBankSendsNone() throws Exception {
        assertThat(parse(entry("", transaction("1.00"))))
                .extracting(BookingEntryDTO::bankReference)
                .containsExactly((String) null);
    }

    @Test
    void usesTheEntryAmountIfTheOnlyTransactionHasNone() throws Exception {
        assertThat(parse(entry("", "<TxDtls><RltdPties><Dbtr><Pty><Nm>Erika</Nm></Pty></Dbtr></RltdPties></TxDtls>")))
                .extracting(BookingEntryDTO::amount)
                .containsExactly(new BigDecimal("9.00"));
    }

    private static String transaction(String amount) {
        return TRANSACTION.formatted(amount);
    }

    private static String entry(String reference, String transactions) {
        return "<Ntry><Amt Ccy=\"EUR\">9.00</Amt><CdtDbtInd>DBIT</CdtDbtInd><Sts><Cd>BOOK</Cd></Sts>"
                + "<BookgDt><Dt>2026-03-04</Dt></BookgDt>" + reference
                + "<NtryDtls>" + transactions + "</NtryDtls></Ntry>";
    }

    private static List<BookingEntryDTO> parse(String entries) throws IOException, Exception {
        final String xml = "<Document xmlns=\"urn:iso:std:iso:20022:tech:xsd:camt.052.001.08\"><BkToCstmrAcctRpt><Rpt>"
                + entries + "</Rpt></BkToCstmrAcctRpt></Document>";
        final ByteArrayOutputStream file = new ByteArrayOutputStream();
        file.write(xml.getBytes(StandardCharsets.UTF_8));
        return new DocumentUnmarshaller().unmarshallFile(Flux.just(file)).collectList().block();
    }
}
