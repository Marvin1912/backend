package com.marvin.grocery.ocr;

import java.util.Arrays;
import java.util.Optional;

/** Image formats accepted by the Claude API, detected from the leading ("magic") bytes of a file. */
public enum ImageFormat {

    /** JPEG images. */
    JPEG("image/jpeg"),
    /** PNG images. */
    PNG("image/png"),
    /** GIF images. */
    GIF("image/gif"),
    /** WebP images. */
    WEBP("image/webp");

    private final String mediaType;

    ImageFormat(String mediaType) {
        this.mediaType = mediaType;
    }

    /**
     * Returns the media type to declare for this format.
     *
     * @return the media type
     */
    public String mediaType() {
        return mediaType;
    }

    /**
     * Detects the format of the given file content.
     *
     * @param bytes the file content
     * @return the detected format, or empty if the content is none of the supported formats
     */
    public static Optional<ImageFormat> detect(byte[] bytes) {
        if (hasBytesAt(bytes, 0, 0xFF, 0xD8, 0xFF)) {
            return Optional.of(JPEG);
        }
        if (hasBytesAt(bytes, 0, 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n')) {
            return Optional.of(PNG);
        }
        if (hasBytesAt(bytes, 0, 'G', 'I', 'F', '8', '7', 'a') || hasBytesAt(bytes, 0, 'G', 'I', 'F', '8', '9', 'a')) {
            return Optional.of(GIF);
        }
        if (hasBytesAt(bytes, 0, 'R', 'I', 'F', 'F') && hasBytesAt(bytes, 8, 'W', 'E', 'B', 'P')) {
            return Optional.of(WEBP);
        }
        return Optional.empty();
    }

    private static boolean hasBytesAt(byte[] bytes, int offset, int... expected) {
        if (bytes.length < offset + expected.length) {
            return false;
        }
        final byte[] wanted = new byte[expected.length];
        for (int i = 0; i < expected.length; i++) {
            wanted[i] = (byte) expected[i];
        }
        return Arrays.equals(bytes, offset, offset + expected.length, wanted, 0, wanted.length);
    }
}
