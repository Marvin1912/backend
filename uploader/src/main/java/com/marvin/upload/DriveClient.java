package com.marvin.upload;

import java.nio.file.Path;
import java.util.List;

/** Abstraction over the remote file storage (Google Drive) used for uploads, listings and deletions. */
public interface DriveClient {

    /**
     * Resolves the id of the folder with the given name.
     *
     * @param folderName the folder name
     * @return the folder id
     * @throws GoogleDriveException if the folder cannot be resolved
     */
    String getFileId(String folderName) throws GoogleDriveException;

    /**
     * Uploads the given file into the given parent folder.
     *
     * @param path   the local file
     * @param parent the parent folder id
     * @throws GoogleDriveException if the upload fails
     */
    void uploadFile(Path path, String parent) throws GoogleDriveException;

    /**
     * Lists all files in the given folder.
     *
     * @param folderId the folder id
     * @return the files in the folder
     * @throws GoogleDriveException if listing fails
     */
    List<DriveFileInfo> listFiles(String folderId) throws GoogleDriveException;

    /**
     * Lists all files of the given mime type in the given folder.
     *
     * @param folderId the folder id
     * @param mimeType the mime type to filter by
     * @return the matching files in the folder
     * @throws GoogleDriveException if listing fails
     */
    List<DriveFileInfo> listFiles(String folderId, String mimeType) throws GoogleDriveException;

    /**
     * Deletes the file with the given id.
     *
     * @param fileId the file id
     * @throws GoogleDriveException if deletion fails
     */
    void deleteFile(String fileId) throws GoogleDriveException;
}
