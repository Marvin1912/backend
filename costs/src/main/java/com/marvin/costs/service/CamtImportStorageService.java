package com.marvin.costs.service;

import com.marvin.camt.parser.StatementNames;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Persists uploaded CAMT files into the directory watched by {@link DirectoryWatcher}. */
@Service
public class CamtImportStorageService {

    private static final Logger LOGGER = LoggerFactory.getLogger(CamtImportStorageService.class);

    private final Path directoryIn;

    /**
     * Constructs a new {@code CamtImportStorageService}.
     *
     * @param directoryIn the directory that {@link DirectoryWatcher} watches for new CAMT files
     */
    public CamtImportStorageService(@Value("${camt.import.file.in}") String directoryIn) {
        this.directoryIn = Path.of(directoryIn);
        ensureDirectory();
    }

    /**
     * Writes the given file bytes into the watched import directory. They are written to a hidden file first, which the
     * watcher ignores, and then moved into place in one step, so that the watcher never sees an incomplete file.
     *
     * @param fileName the name of the file to write
     * @param content  the raw bytes of the file
     * @throws IllegalArgumentException if the target escapes the watched import directory or would be a hidden file
     */
    public void store(String fileName, byte[] content) {
        final Path target = resolveWithinImportDirectory(fileName);
        final Path temporary = target.resolveSibling(".upload-" + UUID.randomUUID() + ".part");
        try {
            try {
                Files.write(temporary, content);
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE);
            } finally {
                Files.deleteIfExists(temporary);
            }
            LOGGER.info("Stored uploaded CAMT file {} for import.", StatementNames.mask(fileName));
        } catch (IOException e) {
            LOGGER.error("Could not store uploaded CAMT file: {}", StatementNames.mask(e));
            throw new UncheckedIOException(e);
        }
    }

    private Path resolveWithinImportDirectory(String fileName) {
        final Path normalizedImportDirectory = directoryIn.toAbsolutePath().normalize();
        final Path target = normalizedImportDirectory.resolve(fileName).normalize();
        if (!target.startsWith(normalizedImportDirectory)) {
            throw new IllegalArgumentException("File name escapes the import directory: " + fileName);
        }
        if (target.getFileName().toString().startsWith(".")) {
            throw new IllegalArgumentException("Hidden files are not imported");
        }
        return target;
    }

    private void ensureDirectory() {
        try {
            if (!Files.exists(directoryIn)) {
                Files.createDirectories(directoryIn);
            }
        } catch (IOException e) {
            LOGGER.error("Could not create CAMT import directory!", e);
            throw new UncheckedIOException(e);
        }
    }
}
