package com.marvin.upload;

/** Signals that a file was not uploaded because the uploader is switched off. */
public class UploadDisabledException extends IllegalStateException {

    /** Creates the exception. */
    public UploadDisabledException() {
        super("Not uploaded: upload is disabled (uploader.enabled=false)");
    }
}
