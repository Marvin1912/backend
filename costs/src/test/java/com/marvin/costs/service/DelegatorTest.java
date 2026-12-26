package com.marvin.costs.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;

import com.marvin.camt.maintenance.DataMaintainer;
import com.marvin.camt.maintenance.IbanMaintenance;
import com.marvin.camt.maintenance.NameMaintenance;
import com.marvin.camt.parser.CamtFileParser;
import com.marvin.camt.parser.DocumentUnmarshaller;
import com.marvin.costs.model.event.NewFileEvent;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** A file which cannot be read completely must fail as a whole. */
@ExtendWith(MockitoExtension.class)
class DelegatorTest {

    private static final String STATEMENT = "<Document xmlns=\"urn:iso:std:iso:20022:tech:xsd:camt.052.001.08\">"
            + "<BkToCstmrAcctRpt><Rpt></Rpt></BkToCstmrAcctRpt></Document>";

    @TempDir
    private Path tempDir;

    @Mock
    private BookingImportService bookingImportService;

    @Test
    void failsForAFileWhichIsNoZip() throws IOException {
        assertFails("no zip".getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void failsForAZipWithoutStatement() throws IOException {
        assertFails(zip());
    }

    @Test
    void failsForATruncatedZip() throws IOException {
        final byte[] complete = zip(STATEMENT, STATEMENT);
        assertFails(Arrays.copyOf(complete, complete.length / 2));
    }

    @Test
    void failsIfOneStatementCannotBeRead() throws IOException {
        assertFails(zip(STATEMENT, "<broken"));
    }

    private void assertFails(byte[] content) throws IOException {
        final Path file = Files.write(tempDir.resolve("statement.zip"), content);
        final Delegator delegator = new Delegator(new CamtFileParser(), new DocumentUnmarshaller(),
                new DataMaintainer(List.of(new NameMaintenance(), new IbanMaintenance())), bookingImportService);

        assertThatThrownBy(() -> delegator.importFile(new NewFileEvent(file))).isInstanceOf(Exception.class);
        verifyNoInteractions(bookingImportService);
    }

    private static byte[] zip(String... documents) throws IOException {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            for (int i = 0; i < documents.length; i++) {
                zip.putNextEntry(new ZipEntry("day" + i + ".xml"));
                zip.write(documents[i].getBytes(StandardCharsets.UTF_8));
            }
        }
        return bytes.toByteArray();
    }
}
