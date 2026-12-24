package com.marvin.upload;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class FileLister {

    private static final Logger LOGGER = LoggerFactory.getLogger(FileLister.class);

    private final String parentFolderName;
    private final DriveClient googleDrive;

    public FileLister(
            @Value("${uploader.parent-folder-name}") String parentFolderName,
            DriveClient googleDrive
    ) {
        this.parentFolderName = parentFolderName;
        this.googleDrive = googleDrive;
    }

    public List<DriveFileInfo> listFiles() {
        LOGGER.info("Listing files in Google Drive folder: {}", parentFolderName);

        try {
            final String folderId = googleDrive.getFileId(parentFolderName);
            final List<DriveFileInfo> driveFiles = googleDrive.listFiles(folderId);

            for (DriveFileInfo file : driveFiles) {
                LOGGER.debug("Found: {} ({})", file.getName(), file.isDirectory() ? "directory" : "file");
            }

            LOGGER.info("Found {} items in Google Drive folder: {}", driveFiles.size(), parentFolderName);
            return driveFiles;

        } catch (GoogleDriveException e) {
            LOGGER.error("Failed to list files in Google Drive folder: {}", parentFolderName, e);
            throw new RuntimeException("Failed to list files in Google Drive folder: " + parentFolderName, e);
        }
    }
}