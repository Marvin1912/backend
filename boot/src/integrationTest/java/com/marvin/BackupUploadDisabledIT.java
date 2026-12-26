package com.marvin;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;

/** Ueberwacht den Backup-Ordner bei abgeschaltetem Uploader (#321): der Lauf ist nicht erfolgreich. */
@TestPropertySource(properties = {"backup.upload.enabled=true", "uploader.enabled=false"})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class BackupUploadDisabledIT extends AbstractIntegrationTest {

    @Value("${backup.upload.watch-dir}")
    private Path watchDir;

    @Value("${backup.upload.done-dir}")
    private Path doneDir;

    @Value("${backup.upload.error-dir}")
    private Path errorDir;

    @BeforeEach
    void cleanDatabase() {
        truncateDataTables();
    }

    @Test
    void runWithDisabledUploaderIsSkipped() throws IOException, InterruptedException {
        // Der Watcher registriert sich nach dem Start in einem eigenen Thread.
        Thread.sleep(1000);
        final Path staged = Files.writeString(Files.createTempFile("it-backup", ".tmp"), "content");
        Files.move(staged, watchDir.resolve("it-backup.zip"), StandardCopyOption.ATOMIC_MOVE);

        final JsonNode run = awaitFinishedRun();

        assertThat(run.get("status").asText()).isEqualTo("SKIPPED");
        assertThat(run.get("uploadSuccess").asBoolean()).isFalse();
        assertThat(run.get("errorMessage").asText()).contains("disabled");
        assertThat(doneDir.resolve("it-backup.zip")).doesNotExist();
        assertThat(errorDir.resolve("it-backup.zip")).exists();
    }

    private JsonNode awaitFinishedRun() throws InterruptedException {
        final Instant deadline = Instant.now().plus(Duration.ofSeconds(30));
        while (Instant.now().isBefore(deadline)) {
            final JsonNode content = parseJson(webTestClient.get().uri("/backups").exchange()
                    .expectStatus().isOk()
                    .expectBody(String.class).returnResult().getResponseBody()).get("content");
            if (!content.isEmpty() && !"IN_PROGRESS".equals(content.get(0).get("status").asText())
                    && !Files.exists(watchDir.resolve("it-backup.zip"))) {
                return content.get(0);
            }
            Thread.sleep(200);
        }
        throw new AssertionError("no finished backup run");
    }
}
