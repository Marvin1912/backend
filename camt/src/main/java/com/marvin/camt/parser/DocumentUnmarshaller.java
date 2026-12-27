package com.marvin.camt.parser;

import com.marvin.camt.model.balance.AccountBalanceDTO;
import com.marvin.camt.model.book_entry.BookingEntryDTO;
import com.marvin.camt.model.book_entry.CreditDebitCodeDTO;
import com.marvin.common.util.NullSafeUtil;
import iso.std.iso._20022.tech.xsd.camt_052_001.AccountIdentification4Choice;
import iso.std.iso._20022.tech.xsd.camt_052_001.AccountReport25;
import iso.std.iso._20022.tech.xsd.camt_052_001.ActiveOrHistoricCurrencyAndAmount;
import iso.std.iso._20022.tech.xsd.camt_052_001.BalanceType10Choice;
import iso.std.iso._20022.tech.xsd.camt_052_001.BalanceType13;
import iso.std.iso._20022.tech.xsd.camt_052_001.CashAccount38;
import iso.std.iso._20022.tech.xsd.camt_052_001.CashAccount39;
import iso.std.iso._20022.tech.xsd.camt_052_001.CashBalance8;
import iso.std.iso._20022.tech.xsd.camt_052_001.DateAndDateTime2Choice;
import iso.std.iso._20022.tech.xsd.camt_052_001.Document;
import iso.std.iso._20022.tech.xsd.camt_052_001.EntryTransaction10;
import iso.std.iso._20022.tech.xsd.camt_052_001.GenericAccountIdentification1;
import iso.std.iso._20022.tech.xsd.camt_052_001.Party40Choice;
import iso.std.iso._20022.tech.xsd.camt_052_001.PartyIdentification135;
import iso.std.iso._20022.tech.xsd.camt_052_001.RemittanceInformation16;
import iso.std.iso._20022.tech.xsd.camt_052_001.ReportEntry10;
import iso.std.iso._20022.tech.xsd.camt_052_001.TransactionParties6;
import jakarta.xml.bind.JAXBContext;
import jakarta.xml.bind.JAXBException;
import jakarta.xml.bind.Unmarshaller;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

@Component
public class DocumentUnmarshaller {

    /** ISO 20022 code of the booked balance at the end of a day. */
    private static final String CLOSING_BOOKED = "CLBD";

    private static Flux<BookingEntryDTO> getBookingEntries(AccountReport25 accountReport) {
        return Flux.fromIterable(accountReport.getNtries())
                .flatMap(DocumentUnmarshaller::getBookingEntries);
    }

    private static Flux<BookingEntryDTO> getBookingEntries(ReportEntry10 entry) {

        final var creditDebitCode = entry.getCdtDbtInd().value();
        final var entryInfo = entry.getAddtlNtryInf();
        final var bookingDate = entry.getBookgDt().getDt();

        final List<EntryTransaction10> transactions = entry.getNtryDtls().stream()
                .flatMap(entryDetail -> entryDetail.getTxDtls().stream())
                .toList();
        final String entryReference = entry.getAcctSvcrRef();
        final boolean single = transactions.size() == 1;

        return Flux.range(0, transactions.size())
                .map(index -> {
                    final EntryTransaction10 transaction = transactions.get(index);
                    // one reference per entry: number the transactions if an entry has several
                    final String reference = entryReference == null || entryReference.isBlank() ? null
                            : single ? entryReference : entryReference + "#" + (index + 1);
                    final BigDecimal amount = NullSafeUtil.eval(single ? entry.getAmt().getValue() : null,
                            transaction.getAmt(), ActiveOrHistoricCurrencyAndAmount::getValue);
                    return getBookingEntry(transaction, creditDebitCode, bookingDate, entryInfo, amount, reference);
                });
    }

    private static BookingEntryDTO getBookingEntry(EntryTransaction10 entryTransaction,
            String creditDebitCode, LocalDate bookingDate, String entryInfo, BigDecimal amount,
            String bankReference) {

        final String debitName = NullSafeUtil.eval(
                null,
                entryTransaction.getRltdPties(),
                TransactionParties6::getDbtr,
                Party40Choice::getPty,
                PartyIdentification135::getNm
        );

        final String debitIban = NullSafeUtil.eval(
                null,
                entryTransaction.getRltdPties(),
                TransactionParties6::getDbtrAcct,
                CashAccount38::getId,
                AccountIdentification4Choice::getIBAN
        );

        final String creditName = NullSafeUtil.eval(
                null,
                entryTransaction.getRltdPties(),
                TransactionParties6::getCdtr,
                Party40Choice::getPty,
                PartyIdentification135::getNm
        );

        final String creditIban = NullSafeUtil.eval(
                null,
                entryTransaction.getRltdPties(),
                TransactionParties6::getCdtrAcct,
                CashAccount38::getId,
                AccountIdentification4Choice::getIBAN
        );

        final String additionalInfo = NullSafeUtil.eval(
                null,
                entryTransaction.getRmtInf(),
                RemittanceInformation16::getUstrds,
                strings -> String.join(", ", strings)
        );

        return new BookingEntryDTO(
                CreditDebitCodeDTO.fromValue(creditDebitCode),
                entryInfo,
                amount,
                bookingDate,
                LocalDate.of(bookingDate.getYear(), bookingDate.getMonth(), 1),
                debitName,
                debitIban,
                creditName,
                creditIban,
                additionalInfo,
                bankReference
        );
    }

    private static Stream<AccountBalanceDTO> getClosingBalances(AccountReport25 accountReport) {
        final AccountIdentification4Choice account =
                NullSafeUtil.eval(null, accountReport.getAcct(), CashAccount39::getId);
        final String iban = NullSafeUtil.eval(null, account, AccountIdentification4Choice::getIBAN);
        final String accountId = iban != null ? iban : NullSafeUtil.eval(
                null, account, AccountIdentification4Choice::getOthr, GenericAccountIdentification1::getId);
        if (accountId == null) {
            return Stream.empty();
        }
        return accountReport.getBals().stream()
                .filter(balance -> CLOSING_BOOKED.equals(NullSafeUtil.eval(null, balance.getTp(),
                        BalanceType13::getCdOrPrtry, BalanceType10Choice::getCd)))
                .map(balance -> getAccountBalance(accountId, balance));
    }

    private static AccountBalanceDTO getAccountBalance(String accountId, CashBalance8 balance) {
        final DateAndDateTime2Choice date = balance.getDt();
        final BigDecimal amount = balance.getAmt().getValue();
        return new AccountBalanceDTO(
                accountId,
                date.getDt() != null ? date.getDt() : date.getDtTm().toLocalDate(),
                CreditDebitCodeDTO.fromValue(balance.getCdtDbtInd().value()) == CreditDebitCodeDTO.DBIT
                        ? amount.negate() : amount,
                balance.getAmt().getCcy());
    }

    /**
     * Reads the closing balances of a statement document. Reports which do not name their account are skipped.
     *
     * @param file the XML document
     * @return the closing balances, empty if the bank sends none
     * @throws IOException if the document cannot be read
     */
    public List<AccountBalanceDTO> readClosingBalances(ByteArrayOutputStream file) throws IOException {
        final Document document;
        try {
            document = (Document) JAXBContext.newInstance(Document.class).createUnmarshaller()
                    .unmarshal(new ByteArrayInputStream(file.toByteArray()));
        } catch (JAXBException e) {
            throw new IOException("The statement cannot be read", e);
        }
        return document.getBkToCstmrAcctRpt().getRpts().stream()
                .flatMap(DocumentUnmarshaller::getClosingBalances)
                .toList();
    }

    public Flux<BookingEntryDTO> unmarshallFile(Flux<ByteArrayOutputStream> zipFileStream)
            throws Exception {

        final JAXBContext jaxbContext = JAXBContext.newInstance(Document.class);

        return zipFileStream
                .flatMap(file ->
                        readDocument(jaxbContext, file)
                                .flatMap(this::getBookingEntries)
                                .filter(bookingEntryDTO -> bookingEntryDTO.debitName() != null)
                );
    }

    private Flux<Document> readDocument(JAXBContext jaxbContext, ByteArrayOutputStream file) {
        return Mono.fromCallable(() -> {
            final Unmarshaller jaxbUnmarshaller = jaxbContext.createUnmarshaller();
            return (Document) jaxbUnmarshaller.unmarshal(
                    new ByteArrayInputStream(file.toByteArray()));
        })
                .subscribeOn(Schedulers.boundedElastic())
                .flux();
    }

    private Flux<BookingEntryDTO> getBookingEntries(Document document) {
        return Flux.fromIterable(document.getBkToCstmrAcctRpt().getRpts())
                .flatMap(DocumentUnmarshaller::getBookingEntries);
    }

}
