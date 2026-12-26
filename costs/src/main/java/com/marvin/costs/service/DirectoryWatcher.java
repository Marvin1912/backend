package com.marvin.costs.service;

import com.marvin.camt.parser.StatementNames;
import com.marvin.costs.model.event.NewFileEvent;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Polls the import directory and publishes a {@link NewFileEvent} for every file which is completely written, one after
 * another. Polling also finds files which were already there at startup and works on network file systems.
 */
@Component
public class DirectoryWatcher {

    private static final Logger LOGGER = LoggerFactory.getLogger(DirectoryWatcher.class);
    private static final long MIN_POLL_MILLIS = 50;
    private static final int POLLS_PER_INTERVAL = 4;

    private final ApplicationEventPublisher eventPublisher;
    private final Path directoryIn;
    private final Path directoryDone;
    private final Path directoryError;
    private final Duration stableInterval;
    private final Map<Path, Observation> observations = new HashMap<>();
    private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();

    /**
     * Constructs a new {@code DirectoryWatcher}.
     *
     * @param eventPublisher the Spring application event publisher
     * @param directoryIn    the path of the directory to watch for new files
     * @param directoryDone  the path of the directory for imported files
     * @param directoryError the path of the directory for files whose import failed
     * @param stableInterval how long size and modification time must not change before a file is imported
     */
    public DirectoryWatcher(
            ApplicationEventPublisher eventPublisher,
            @Value("${camt.import.file.in}") String directoryIn,
            @Value("${camt.import.file.done}") String directoryDone,
            @Value("${camt.import.file.error:${camt.import.file.in}/error}") String directoryError,
            @Value("${camt.import.file.stable-interval:2s}") Duration stableInterval
    ) {
        this.eventPublisher = eventPublisher;
        this.directoryIn = Path.of(directoryIn);
        this.directoryDone = Path.of(directoryDone);
        this.directoryError = Path.of(directoryError);
        this.stableInterval = stableInterval;
    }

    /** Starts polling when the application is ready. */
    @EventListener(ApplicationReadyEvent.class)
    public void startUpWatchService() {
        final long delay = Math.max(MIN_POLL_MILLIS, stableInterval.toMillis() / POLLS_PER_INTERVAL);
        executor.scheduleWithFixedDelay(this::scanSafely, 0, delay, TimeUnit.MILLISECONDS);
    }

    /** Stops polling on application shutdown. */
    @PreDestroy
    public void stopUpWatchService() {
        executor.shutdown();
    }

    /** Looks at the import directory once and imports every file which stayed unchanged long enough. */
    void scan() throws IOException {
        if (!Files.isDirectory(directoryIn)) {
            return;
        }
        final List<Path> files;
        try (Stream<Path> paths = Files.list(directoryIn)) {
            files = paths
                    .filter(Files::isRegularFile)
                    .filter(path -> !path.getFileName().toString().startsWith("."))
                    .sorted()
                    .toList();
        }
        observations.keySet().retainAll(files);
        files.forEach(this::check);
    }

    private void scanSafely() {
        try {
            scan();
        } catch (Throwable e) {
            // Anything thrown out of here would end the polling for good
            LOGGER.error("Could not scan the CAMT import directory: {}", e.getClass().getName());
        }
    }

    private void check(Path file) {
        final Snapshot snapshot = Snapshot.of(file);
        if (snapshot == null) {
            return;
        }
        final Observation observation = observations.get(file);
        if (observation == null || !observation.snapshot().equals(snapshot)) {
            observations.put(file, new Observation(snapshot, System.nanoTime(), false));
        } else if (!observation.handled() && System.nanoTime() - observation.since() >= stableInterval.toNanos()) {
            // Remembered as handled, so that a file which cannot be moved away is not imported over and over
            observations.put(file, new Observation(snapshot, observation.since(), true));
            importAndMove(file, snapshot);
        }
    }

    private void importAndMove(Path file, Snapshot snapshot) {
        final String name = StatementNames.mask(file.getFileName());
        boolean successful = false;
        try {
            eventPublisher.publishEvent(new NewFileEvent(file));
            successful = true;
        } catch (Exception e) {
            // Only the type: messages of parser and database errors can contain booking data
            LOGGER.error("Import of {} failed: {}", name, e.getClass().getName());
        }

        if (!snapshot.equals(Snapshot.of(file))) {
            LOGGER.warn("{} changed during the import and is looked at again", name);
            return;
        }
        final Path directory = successful ? directoryDone : directoryError;
        try {
            Files.createDirectories(directory);
            if (successful) {
                Files.move(file, directory.resolve(file.getFileName()), StandardCopyOption.REPLACE_EXISTING);
            } else {
                Files.move(file, unusedTarget(directory, file.getFileName().toString()));
            }
            observations.remove(file);
            LOGGER.info("Moved {} to {}!", name, directory);
        } catch (IOException e) {
            LOGGER.error("Failed to move file {} to {}: {}", name, directory, e.getClass().getName());
        }
    }

    private static Path unusedTarget(Path directory, String fileName) {
        final int dot = fileName.lastIndexOf('.');
        final String base = dot < 0 ? fileName : fileName.substring(0, dot);
        final String extension = dot < 0 ? "" : fileName.substring(dot);
        Path target = directory.resolve(fileName);
        for (int number = 1; Files.exists(target); number++) {
            target = directory.resolve(base + "-" + number + extension);
        }
        return target;
    }

    private record Observation(Snapshot snapshot, long since, boolean handled) {

    }

    /**
     * What changes while a file is written or replaced.
     *
     * @param size     the size in bytes
     * @param modified the modification time
     * @param fileKey  the identity of the file, which another file moved into place does not share
     */
    private record Snapshot(long size, FileTime modified, String fileKey) {

        static Snapshot of(Path file) {
            try {
                final BasicFileAttributes attributes = Files.readAttributes(file, BasicFileAttributes.class);
                return new Snapshot(attributes.size(), attributes.lastModifiedTime(),
                        Objects.toString(attributes.fileKey()));
            } catch (IOException e) {
                return null;
            }
        }
    }
}
