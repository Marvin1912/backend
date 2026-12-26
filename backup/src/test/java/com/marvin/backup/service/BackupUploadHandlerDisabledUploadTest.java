package com.marvin.backup.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.marvin.backup.entity.BackupRunEntity;
import com.marvin.backup.model.event.BackupFileEvent;
import com.marvin.upload.DriveClient;
import com.marvin.upload.Uploader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BackupUploadHandlerDisabledUploadTest {

    @TempDir
    private Path tempDir;

    @Test
    void disabledUploadIsRecordedAsSkippedAndFileIsNotMovedToDone() throws IOException {
        final DriveClient driveClient = mock(DriveClient.class);
        final BackupTrackingService tracking = mock(BackupTrackingService.class);
        final Path doneDir = tempDir.resolve("done");
        final Path errorDir = tempDir.resolve("error");
        final BackupUploadHandler handler = new BackupUploadHandler(
                new Uploader(false, tempDir.toString(), "parent", driveClient), tracking,
                doneDir.toString(), errorDir.toString(), "db-backups");
        final Path backupFile = Files.writeString(tempDir.resolve("backup.zip"), "content");

        handler.handleBackupFile(new BackupFileEvent(backupFile));

        verify(tracking).completeSkipped(any(), any());
        verify(tracking, never()).completeSuccess(any(BackupRunEntity.class));
        verifyNoInteractions(driveClient);
        assertThat(doneDir.resolve("backup.zip")).doesNotExist();
        assertThat(errorDir.resolve("backup.zip")).exists();
    }
}
