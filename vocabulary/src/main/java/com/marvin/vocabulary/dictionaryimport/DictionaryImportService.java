package com.marvin.vocabulary.dictionaryimport;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicBoolean;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;

/**
 * Streams the preprocessed dictionary file into the database. Pure loader: all derived values come from the file.
 */
@Slf4j
@Service
public class DictionaryImportService {

    private static final int MIN_LINES_FOR_EARLY_ABORT = 1000;
    private static final int PROGRESS_LOG_INTERVAL = 100_000;

    private final DictionaryImportStore store;
    private final DictionaryFileParser parser;
    private final Path file;
    private final double maxBadLineRatio;
    private final int batchSize;
    private final Scheduler scheduler;

    private final AtomicBoolean running = new AtomicBoolean();
    private volatile DictionaryImportStatus status = new DictionaryImportStatus(ImportState.IDLE, null, null, 0, 0, null, null, null, null, null);

    @Autowired
    public DictionaryImportService(final DictionaryImportStore store, final DictionaryFileParser parser,
            @Value("${vocabulary.dictionary.import.file:/data/kaikki/dictionary-en-v1.jsonl.gz}") final String file,
            @Value("${vocabulary.dictionary.import.max-bad-line-ratio:0.001}") final double maxBadLineRatio,
            @Value("${vocabulary.dictionary.import.batch-size:5000}") final int batchSize) {
        this(store, parser, file, maxBadLineRatio, batchSize, Schedulers.boundedElastic());
    }

    DictionaryImportService(final DictionaryImportStore store, final DictionaryFileParser parser, final String file,
            final double maxBadLineRatio, final int batchSize, final Scheduler scheduler) {
        this.store = store;
        this.parser = parser;
        this.file = Path.of(file);
        this.maxBadLineRatio = maxBadLineRatio;
        this.batchSize = batchSize;
        this.scheduler = scheduler;
    }

    public DictionaryImportStatus status() {
        return status;
    }

    /**
     * Starts the import asynchronously. This method performs a blocking database check and must not run on an event-loop thread.
     *
     * @param force whether existing data is replaced
     * @return whether the import was started
     */
    public StartResult start(final boolean force) {
        if (!running.compareAndSet(false, true)) {
            return StartResult.ALREADY_RUNNING;
        }
        try {
            if (!force && store.hasData()) {
                running.set(false);
                return StartResult.DATA_PRESENT;
            }
        } catch (RuntimeException e) {
            running.set(false);
            throw e;
        }
        status = new DictionaryImportStatus(ImportState.RUNNING, Instant.now(), null, 0, 0, null, null, null, null, null);
        scheduler.schedule(() -> execute(force));
        return StartResult.STARTED;
    }

    private void execute(final boolean force) {
        try {
            load(force);
        } catch (IOException | RuntimeException e) {
            log.error("Dictionary import failed", e);
            status = withState(ImportState.FAILED, e.getMessage() == null ? e.toString() : e.getMessage());
        } finally {
            running.set(false);
        }
    }

    private void load(final boolean force) throws IOException {
        final long startNanos = System.nanoTime();
        try (BufferedReader reader = DictionaryFileParser.open(file)) {
            final String header = reader.readLine();
            if (header == null) {
                throw new DictionaryImportException("Datei ist leer");
            }
            final DictionaryFileMeta meta = parser.parseMeta(header);
            status = new DictionaryImportStatus(ImportState.RUNNING, status.startedAt(), null, 0, 0, null, meta.formatVersion(),
                    meta.sourceSha256(), meta.generatedAt(), meta.wordCount());
            log.info("Dictionary import started: {} words announced, source sha256 {}", meta.wordCount(), meta.sourceSha256());
            try (DictionaryImportSession session = store.begin(force)) {
                final long words = streamWords(reader, session);
                if (words != meta.wordCount()) {
                    throw new DictionaryImportException("word_count im Header (" + meta.wordCount() + ") passt nicht zur Anzahl gelesener Woerter ("
                            + words + "), Datei moeglicherweise abgeschnitten");
                }
                session.commit(meta, words);
                status = withState(ImportState.DONE, null);
                log.info("Dictionary import finished: {} words, {} skipped lines, {} s", words, status.skippedLines(),
                        (System.nanoTime() - startNanos) / 1_000_000_000L);
            }
            vacuumQuietly();
        }
    }

    private void vacuumQuietly() {
        try {
            store.vacuum();
        } catch (RuntimeException e) {
            log.warn("VACUUM after dictionary import failed, suggestions stay correct but slower until the next vacuum", e);
        }
    }

    private long streamWords(final BufferedReader reader, final DictionaryImportSession session) throws IOException {
        final DictionaryBatchFormatter formatter = new DictionaryBatchFormatter();
        final long startNanos = System.nanoTime();
        long lines = 0;
        long skipped = 0;
        String line;
        while ((line = reader.readLine()) != null) {
            if (line.isBlank()) {
                continue;
            }
            lines++;
            try {
                formatter.add(parser.parseWord(line));
            } catch (DictionaryImportException e) {
                skipped++;
                log.warn("Dictionary line {} skipped: {}", lines + 1, e.getMessage());
                if (lines >= MIN_LINES_FOR_EARLY_ABORT) {
                    checkBadLineRatio(skipped, lines);
                }
            }
            if (formatter.bufferedWords() >= batchSize) {
                session.writeBatch(formatter.drain());
            }
            updateProgress(formatter.totalWords(), skipped, startNanos);
        }
        session.writeBatch(formatter.drain());
        checkBadLineRatio(skipped, lines);
        updateProgress(formatter.totalWords(), skipped, startNanos);
        return formatter.totalWords();
    }

    private void checkBadLineRatio(final long skipped, final long lines) {
        if (skipped > 0 && (double) skipped / lines > maxBadLineRatio) {
            throw new DictionaryImportException("Zu viele defekte Zeilen: " + skipped + " von " + lines + " (Schwelle " + maxBadLineRatio + ")");
        }
    }

    private void updateProgress(final long words, final long skipped, final long startNanos) {
        final DictionaryImportStatus current = status;
        status = new DictionaryImportStatus(current.state(), current.startedAt(), current.finishedAt(), words, skipped, current.error(),
                current.formatVersion(), current.sourceSha256(), current.generatedAt(), current.headerWordCount());
        if (words > 0 && words % PROGRESS_LOG_INTERVAL == 0) {
            final double seconds = Math.max((System.nanoTime() - startNanos) / 1e9, 0.001);
            log.info("Dictionary import progress: {} words ({} words/s)", words, Math.round(words / seconds));
        }
    }

    private DictionaryImportStatus withState(final ImportState state, final String error) {
        final DictionaryImportStatus current = status;
        return new DictionaryImportStatus(state, current.startedAt(), Instant.now(), current.wordsImported(), current.skippedLines(), error,
                current.formatVersion(), current.sourceSha256(), current.generatedAt(), current.headerWordCount());
    }
}
