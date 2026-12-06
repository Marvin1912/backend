package com.marvin.vocabulary.dictionaryimport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.scheduler.Schedulers;

@ExtendWith(MockitoExtension.class)
class DictionaryImportServiceTest {

    @Mock
    private DictionaryImportStore store;

    @Mock
    private DictionaryImportSession session;

    @TempDir
    private Path dir;

    private Path file;

    @BeforeEach
    void setUp() {
        file = dir.resolve("dictionary.jsonl.gz");
    }

    private DictionaryImportService service(final double maxBadLineRatio, final int batchSize) {
        return new DictionaryImportService(store, new DictionaryFileParser(), file.toString(), maxBadLineRatio, batchSize, Schedulers.immediate());
    }

    private void writeFixture(final String... replaceLines) throws IOException {
        final List<String> lines = DictionaryFileParserTest.fixtureLines();
        final StringBuilder sb = new StringBuilder();
        for (final String line : lines) {
            sb.append(line).append('\n');
        }
        for (final String extra : replaceLines) {
            sb.append(extra).append('\n');
        }
        TestFiles.writeGzip(file, sb.toString());
    }

    @Test
    void shouldImportContractFixtureAndCommit() throws IOException {
        writeFixture();
        when(store.hasData()).thenReturn(false);
        when(store.begin(false)).thenReturn(session);

        final StartResult result = service(0.001, 3).start(false);

        assertEquals(StartResult.STARTED, result);
        final ArgumentCaptor<CopyBatch> batches = ArgumentCaptor.forClass(CopyBatch.class);
        verify(session, times(3)).writeBatch(batches.capture());
        assertEquals(List.of(3, 3, 1), batches.getAllValues().stream().map(b -> b.words().split("\n").length).toList());
        verify(session).commit(any(DictionaryFileMeta.class), org.mockito.ArgumentMatchers.eq(7L));
        verify(session).close();
    }

    @Test
    void statusShouldReportDoneWithCountersAndHeaderInfo() throws IOException {
        writeFixture();
        when(store.begin(false)).thenReturn(session);
        final DictionaryImportService service = service(0.001, 100);

        service.start(false);

        final DictionaryImportStatus status = service.status();
        assertEquals(ImportState.DONE, status.state());
        assertEquals(7, status.wordsImported());
        assertEquals(0, status.skippedLines());
        assertEquals(1, status.formatVersion());
        assertEquals("a2d88daec65f699a0d3a246008856934f31b38be698342277820f1d95e803ab6", status.sourceSha256());
        assertNotNull(status.finishedAt());
        assertNull(status.error());
    }

    @Test
    void shouldFailOnWrongFormatVersionWithoutWriting() throws IOException {
        TestFiles.writeGzip(file, "{\"_meta\": {\"format_version\": 2, \"word_count\": 0}}\n");
        final DictionaryImportService service = service(0.001, 100);

        service.start(false);

        assertEquals(ImportState.FAILED, service.status().state());
        assertTrue(service.status().error().contains("format_version"));
        verify(store, never()).begin(anyBoolean());
    }

    @Test
    void shouldSkipAndCountBrokenLine() throws IOException {
        final List<String> lines = DictionaryFileParserTest.fixtureLines();
        final StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lines.size(); i++) {
            sb.append(lines.get(i)).append('\n');
            if (i == 3) {
                sb.append("{this is broken\n");
            }
        }
        TestFiles.writeGzip(file, sb.toString());
        when(store.begin(false)).thenReturn(session);
        final DictionaryImportService service = service(0.5, 100);

        service.start(false);

        assertEquals(ImportState.DONE, service.status().state());
        assertEquals(1, service.status().skippedLines());
        assertEquals(7, service.status().wordsImported());
        verify(session).commit(any(DictionaryFileMeta.class), org.mockito.ArgumentMatchers.eq(7L));
    }

    @Test
    void shouldAbortWhenTooManyLinesAreBroken() throws IOException {
        writeFixture("{broken", "{broken");
        when(store.begin(false)).thenReturn(session);
        final DictionaryImportService service = service(0.001, 100);

        service.start(false);

        assertEquals(ImportState.FAILED, service.status().state());
        assertTrue(service.status().error().contains("defekt"));
        verify(session, never()).commit(any(), org.mockito.ArgumentMatchers.anyLong());
        verify(session).close();
    }

    @Test
    void shouldFailWhenWordCountDoesNotMatchHeader() throws IOException {
        final List<String> lines = new ArrayList<>(DictionaryFileParserTest.fixtureLines());
        lines.remove(lines.size() - 1);
        TestFiles.writeGzip(file, String.join("\n", lines) + "\n");
        when(store.begin(false)).thenReturn(session);
        final DictionaryImportService service = service(0.5, 100);

        service.start(false);

        assertEquals(ImportState.FAILED, service.status().state());
        assertTrue(service.status().error().contains("word_count"));
        verify(session, never()).commit(any(), org.mockito.ArgumentMatchers.anyLong());
    }

    @Test
    void shouldFailWhenFileIsMissing() {
        final DictionaryImportService service = service(0.001, 100);

        service.start(false);

        assertEquals(ImportState.FAILED, service.status().state());
        verify(store, never()).begin(anyBoolean());
    }

    @Test
    void shouldFailAndCloseSessionWhenWriterThrows() throws IOException {
        writeFixture();
        when(store.begin(false)).thenReturn(session);
        org.mockito.Mockito.doThrow(new DictionaryImportException("db kaputt")).when(session).writeBatch(any());
        final DictionaryImportService service = service(0.001, 100);

        service.start(false);

        assertEquals(ImportState.FAILED, service.status().state());
        assertEquals("db kaputt", service.status().error());
        verify(session).close();
    }

    @Test
    void shouldReturnDataPresentWithoutForce() throws IOException {
        writeFixture();
        when(store.hasData()).thenReturn(true);
        final DictionaryImportService service = service(0.001, 100);

        assertEquals(StartResult.DATA_PRESENT, service.start(false));

        verify(store, never()).begin(anyBoolean());
        assertEquals(ImportState.IDLE, service.status().state());
    }

    @Test
    void shouldImportWithForceEvenIfDataPresent() throws IOException {
        writeFixture();
        when(store.begin(true)).thenReturn(session);

        assertEquals(StartResult.STARTED, service(0.001, 100).start(true));

        verify(store, never()).hasData();
        verify(store).begin(true);
    }

    @Test
    void shouldRejectSecondStartWhileRunning() throws IOException {
        writeFixture();
        when(store.hasData()).thenReturn(false);
        final DictionaryImportService service = new DictionaryImportService(store, new DictionaryFileParser(), file.toString(), 0.001, 100,
                Schedulers.fromExecutor(command -> { }));

        assertEquals(StartResult.STARTED, service.start(false));
        assertEquals(StartResult.ALREADY_RUNNING, service.start(false));
        assertEquals(ImportState.RUNNING, service.status().state());
    }

    @Test
    void shouldAllowRestartAfterFailure() {
        final DictionaryImportService service = service(0.001, 100);
        service.start(false);
        assertEquals(ImportState.FAILED, service.status().state());

        assertEquals(StartResult.STARTED, service.start(false));
    }

    @Test
    void fixtureResourceShouldBeReadableAsUtf8() throws IOException {
        assertEquals(8, DictionaryFileParserTest.fixtureLines().size());
        assertTrue(new String(DictionaryFileParserTest.class.getResourceAsStream("/dictionary/expected-output.jsonl").readAllBytes(),
                StandardCharsets.UTF_8).contains("haʊ̯s"));
    }
}
