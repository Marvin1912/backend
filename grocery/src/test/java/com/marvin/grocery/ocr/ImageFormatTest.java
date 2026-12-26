package com.marvin.grocery.ocr;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Verifies the magic-byte based image type detection. */
@DisplayName("ImageFormat")
class ImageFormatTest {

    @ParameterizedTest
    @CsvSource({
        "89504E470D0A1A0A, image/png",
        "FFD8FFE000104A464946, image/jpeg",
        "474946383961, image/gif",
        "474946383761, image/gif",
        "524946462400000057454250, image/webp"})
    @DisplayName("detects the supported formats by their leading bytes")
    void detect_SupportedFormat(String hex, String mediaType) {
        assertEquals(Optional.of(mediaType), ImageFormat.detect(java.util.HexFormat.of().parseHex(hex)).map(ImageFormat::mediaType));
    }

    @ParameterizedTest
    @CsvSource({
        "000000186674797068656963", "524946462400000057415645", "424D", "49492A00", "010203", "''"})
    @DisplayName("does not detect HEIC, WAV, BMP, TIFF, arbitrary or empty content")
    void detect_UnsupportedContent(String hex) {
        assertEquals(Optional.empty(), ImageFormat.detect(java.util.HexFormat.of().parseHex(hex)));
    }

    @ParameterizedTest
    @CsvSource({"PNG", "GIF"})
    @DisplayName("does not detect a format from text that merely starts like its name")
    void detect_NameOnly(String text) {
        assertEquals(Optional.empty(), ImageFormat.detect(text.getBytes(StandardCharsets.US_ASCII)));
    }
}
