package com.marvin.upload;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** In-memory, thread-safe {@link DriveClient} for offline operation and integration tests. */
@Component
@ConditionalOnProperty(name = "uploader.drive.mode", havingValue = "stub")
public class StubDriveClient implements DriveClient {

    private static final Logger LOGGER = LoggerFactory.getLogger(StubDriveClient.class);
    private static final String FOLDER_ID_PREFIX = "stub-folder-";
    private static final String UPLOAD_MIME_TYPE = "application/zip";

    private final Map<String, StoredFile> files = new ConcurrentHashMap<>();

    @Override
    public String getFileId(final String folderName) {
        LOGGER.info("[stub] Resolving folder {}", folderName);
        return FOLDER_ID_PREFIX + folderName;
    }

    @Override
    public void uploadFile(final Path path, final String parent) throws GoogleDriveException {
        final long size;
        try {
            size = Files.size(path);
        } catch (IOException e) {
            throw new GoogleDriveException(e);
        }
        final String id = UUID.randomUUID().toString();
        files.put(id, new StoredFile(id, path.getFileName().toString(), parent, size));
        LOGGER.info("[stub] Uploaded file {} ({} bytes) to {} with id {}", path.getFileName(), size, parent, id);
    }

    @Override
    public List<DriveFileInfo> listFiles(final String folderId) {
        LOGGER.info("[stub] Listing files in folder {}", folderId);
        return files.values().stream()
                .filter(file -> file.parent().equals(folderId))
                .map(StubDriveClient::toInfo)
                .toList();
    }

    @Override
    public List<DriveFileInfo> listFiles(final String folderId, final String mimeType) {
        return listFiles(folderId).stream()
                .filter(info -> mimeType.equals(info.getMimeType()))
                .toList();
    }

    @Override
    public void deleteFile(final String fileId) {
        final boolean removed = files.remove(fileId) != null;
        LOGGER.info("[stub] Deleted file {} (existed: {})", fileId, removed);
    }

    private static DriveFileInfo toInfo(final StoredFile file) {
        return new DriveFileInfo(file.id(), file.name(), UPLOAD_MIME_TYPE, file.size(), null, null);
    }

    private record StoredFile(String id, String name, String parent, long size) {
    }
}
