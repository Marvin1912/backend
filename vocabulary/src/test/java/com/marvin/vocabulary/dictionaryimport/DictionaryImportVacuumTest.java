package com.marvin.vocabulary.dictionaryimport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.scheduler.Schedulers;

@ExtendWith(MockitoExtension.class)
class DictionaryImportVacuumTest {

    @Mock
    private DictionaryImportStore store;

    @Mock
    private DictionaryImportSession session;

    @TempDir
    private Path dir;

    private Path file;

    @BeforeEach
    void setUp() throws IOException {
        file = dir.resolve("dictionary.jsonl.gz");
        final StringBuilder sb = new StringBuilder();
        for (final String line : DictionaryFileParserTest.fixtureLines()) {
            sb.append(line).append('\n');
        }
        TestFiles.writeGzip(file, sb.toString());
    }

    private DictionaryImportService service() {
        return new DictionaryImportService(store, new DictionaryFileParser(), file.toString(), 0.001, 100, Schedulers.immediate());
    }

    @Test
    void shouldVacuumAfterCommitAndAfterSessionIsClosed() {
        when(store.hasData()).thenReturn(false);
        when(store.begin(false)).thenReturn(session);

        service().start(false);

        final InOrder order = inOrder(session, store);
        order.verify(session).commit(any(DictionaryFileMeta.class), org.mockito.ArgumentMatchers.anyLong());
        order.verify(session).close();
        order.verify(store).vacuum();
    }

    @Test
    void shouldStayDoneWhenVacuumFails() {
        when(store.hasData()).thenReturn(false);
        when(store.begin(false)).thenReturn(session);
        doThrow(new DictionaryImportException("vacuum kaputt")).when(store).vacuum();

        final DictionaryImportService service = service();
        service.start(false);

        assertEquals(ImportState.DONE, service.status().state());
    }

    @Test
    void shouldNotVacuumWhenImportFails() {
        when(store.begin(anyBoolean())).thenReturn(session);
        doThrow(new DictionaryImportException("commit kaputt")).when(session).commit(any(DictionaryFileMeta.class),
                org.mockito.ArgumentMatchers.anyLong());

        final DictionaryImportService service = service();
        service.start(true);

        assertEquals(ImportState.FAILED, service.status().state());
        verify(store, never()).vacuum();
    }
}
