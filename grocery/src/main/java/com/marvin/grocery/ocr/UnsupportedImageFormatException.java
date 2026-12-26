package com.marvin.grocery.ocr;

/** Thrown when an uploaded file is not in an image format that can be processed. */
public class UnsupportedImageFormatException extends RuntimeException {

    /** Creates a new exception with a message suitable for showing to the user. */
    public UnsupportedImageFormatException() {
        super("Nicht unterstütztes Bildformat. Bitte ein Bild als JPEG, PNG, GIF oder WebP hochladen (HEIC wird nicht unterstützt).");
    }
}
