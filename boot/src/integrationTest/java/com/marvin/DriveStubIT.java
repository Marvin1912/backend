package com.marvin;

import static org.assertj.core.api.Assertions.assertThat;

import com.marvin.upload.DriveClient;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

/** Prueft, dass Google Drive durch den In-Memory-Stub ersetzt ist und die Datei-Endpunkte damit funktionieren (uploader). */
class DriveStubIT extends AbstractIntegrationTest {

    @Autowired
    private DriveClient driveClient;

    @Value("${uploader.parent-folder-name}")
    private String parentFolderName;

    @Test
    void driveClientIsTheStubAndFileEndpointsWorkAgainstIt() throws Exception {
        assertThat(driveClient.getClass().getSimpleName()).isEqualTo("StubDriveClient");

        final Path file = Files.createTempFile("it-export-", ".zip");
        Files.writeString(file, "dummy");
        final String folderId = driveClient.getFileId(parentFolderName);
        driveClient.uploadFile(file, folderId);

        webTestClient.get().uri("/files/list").exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.success").isEqualTo(true)
                .jsonPath("$.files[?(@.name=='" + file.getFileName() + "')]").exists();
    }
}
