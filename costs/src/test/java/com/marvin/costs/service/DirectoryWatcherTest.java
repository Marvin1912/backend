package com.marvin.costs.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.marvin.costs.model.event.NewFileEvent;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DirectoryWatcherTest {

    private static final Duration STABLE = Duration.ofMillis(200);

    @TempDir
    private Path in;

    private Path done;
    private Path error;
    private final List<String> imported = new ArrayList<>();
    private DirectoryWatcher watcher;

    @BeforeEach
    void createWatcher() {
        done = in.resolve("done");
        error = in.resolve("error");
        watcher = new DirectoryWatcher(event -> {
            final Path file = ((NewFileEvent) event).path();
            imported.add(file.getFileName().toString());
            if (file.getFileName().toString().startsWith("broken")) {
                throw new IllegalStateException("cannot read");
            }
        }, in.toString(), done.toString(), error.toString(), STABLE);
    }

    @Test
    void importsAFileOnlyWhenItStoppedChanging() throws Exception {
        final Path file = Files.writeString(in.resolve("a.zip"), "first");
        watcher.scan();
        Thread.sleep(STABLE.toMillis() + 50);
        Files.writeString(file, "second", StandardOpenOption.APPEND);
        watcher.scan();
        assertThat(imported).isEmpty();

        scanUntilStable();

        assertThat(imported).containsExactly("a.zip");
        assertThat(done.resolve("a.zip")).hasContent("firstsecond");
        assertThat(file).doesNotExist();
    }

    @Test
    void aGrowingFileDoesNotHoldUpOtherFiles() throws Exception {
        final Path growing = Files.writeString(in.resolve("growing.zip"), "x");
        Files.writeString(in.resolve("ready.zip"), "x");
        watcher.scan();
        Thread.sleep(STABLE.toMillis() + 50);
        Files.writeString(growing, "x", StandardOpenOption.APPEND);

        watcher.scan();

        assertThat(imported).containsExactly("ready.zip");
        assertThat(growing).exists();
    }

    @Test
    void movesAFailedFileToTheErrorDirectoryAndContinues() throws Exception {
        Files.writeString(in.resolve("broken.zip"), "x");
        Files.writeString(in.resolve("good.zip"), "x");

        scanUntilStable();

        assertThat(imported).containsExactly("broken.zip", "good.zip");
        assertThat(error.resolve("broken.zip")).exists();
        assertThat(done.resolve("broken.zip")).doesNotExist();
        assertThat(done.resolve("good.zip")).exists();
    }

    @Test
    void keepsEarlierFailedFilesOfTheSameName() throws Exception {
        Files.writeString(in.resolve("broken.zip"), "first");
        scanUntilStable();
        Files.writeString(in.resolve("broken.zip"), "second");

        scanUntilStable();

        assertThat(error.resolve("broken.zip")).hasContent("first");
        assertThat(error.resolve("broken-1.zip")).hasContent("second");
    }

    @Test
    void ignoresHiddenFilesAndDirectories() throws IOException, InterruptedException {
        Files.writeString(in.resolve(".upload.part"), "x");
        Files.createDirectory(in.resolve("folder"));

        scanUntilStable();

        assertThat(imported).isEmpty();
        assertThat(in.resolve(".upload.part")).exists();
    }

    private void scanUntilStable() throws IOException, InterruptedException {
        watcher.scan();
        Thread.sleep(STABLE.toMillis() + 50);
        watcher.scan();
    }
}
