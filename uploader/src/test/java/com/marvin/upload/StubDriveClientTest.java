package com.marvin.upload;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Unit tests for {@link StubDriveClient}. */
@DisplayName("StubDriveClientTest")
class StubDriveClientTest {

    private StubDriveClient client;

    @TempDir
    private Path tempDir;

    @BeforeEach
    void setUp() {
        client = new StubDriveClient();
    }

    private Path createFile(final String name, final String content) throws IOException {
        return Files.writeString(tempDir.resolve(name), content);
    }

    @Test
    @DisplayName("getFileId returns a deterministic id per folder name")
    void getFileIdIsDeterministic() throws GoogleDriveException {
        final String first = client.getFileId("db-backups");
        final String second = client.getFileId("db-backups");

        assertEquals(first, second);
        assertNotEquals(first, client.getFileId("other"));
    }

    @Test
    @DisplayName("uploadFile records the file which is then listed in its folder")
    void uploadedFileIsListed() throws Exception {
        final String folderId = client.getFileId("db-backups");

        client.uploadFile(createFile("a.zip", "hello"), folderId);

        final List<DriveFileInfo> files = client.listFiles(folderId);
        assertEquals(1, files.size());
        assertEquals("a.zip", files.get(0).getName());
        assertEquals(5L, files.get(0).getSize());
        assertTrue(files.get(0).getId() != null && !files.get(0).getId().isBlank());
    }

    @Test
    @DisplayName("listFiles only returns files of the requested folder")
    void listFilesIsScopedByFolder() throws Exception {
        final String folderA = client.getFileId("a");
        final String folderB = client.getFileId("b");

        client.uploadFile(createFile("a.zip", "x"), folderA);

        assertEquals(1, client.listFiles(folderA).size());
        assertTrue(client.listFiles(folderB).isEmpty());
    }

    @Test
    @DisplayName("listFiles with mimeType filters by mime type")
    void listFilesFiltersByMimeType() throws Exception {
        final String folderId = client.getFileId("a");
        client.uploadFile(createFile("a.zip", "x"), folderId);

        assertEquals(1, client.listFiles(folderId, "application/zip").size());
        assertTrue(client.listFiles(folderId, "text/plain").isEmpty());
    }

    @Test
    @DisplayName("deleteFile removes the recorded file")
    void deleteFileRemovesFile() throws Exception {
        final String folderId = client.getFileId("a");
        client.uploadFile(createFile("a.zip", "x"), folderId);
        final String fileId = client.listFiles(folderId).get(0).getId();

        client.deleteFile(fileId);

        assertTrue(client.listFiles(folderId).isEmpty());
    }

    @Test
    @DisplayName("each upload receives a unique id")
    void uploadsGetUniqueIds() throws Exception {
        final String folderId = client.getFileId("a");
        client.uploadFile(createFile("a.zip", "x"), folderId);
        client.uploadFile(createFile("b.zip", "y"), folderId);

        final List<DriveFileInfo> files = client.listFiles(folderId);
        assertEquals(2, files.size());
        assertNotEquals(files.get(0).getId(), files.get(1).getId());
    }
}
