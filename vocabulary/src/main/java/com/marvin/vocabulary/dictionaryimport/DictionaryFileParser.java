package com.marvin.vocabulary.dictionaryimport;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.GZIPInputStream;
import org.springframework.stereotype.Component;

/**
 * Reads and maps the lines of the preprocessed dictionary file (format version 1).
 */
@Component
public class DictionaryFileParser {

    static final int SUPPORTED_FORMAT_VERSION = 1;

    private static final int BUFFER_SIZE = 1 << 16;

    private final ObjectMapper mapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    /**
     * Opens the gzip-compressed JSONL file for line-wise reading.
     *
     * @param file path of the {@code .jsonl.gz} file
     * @return a buffered UTF-8 reader over the decompressed content
     * @throws IOException if the file cannot be opened
     */
    public static BufferedReader open(final Path file) throws IOException {
        return new BufferedReader(new InputStreamReader(new GZIPInputStream(Files.newInputStream(file), BUFFER_SIZE), StandardCharsets.UTF_8),
                BUFFER_SIZE);
    }

    /**
     * Parses and validates the header line.
     *
     * @param line the first line of the file
     * @return the header
     * @throws DictionaryImportException if the line is not a header or the format version is unsupported
     */
    public DictionaryFileMeta parseMeta(final String line) {
        final MetaLine wrapper;
        try {
            wrapper = mapper.readValue(line, MetaLine.class);
        } catch (JsonProcessingException e) {
            throw new DictionaryImportException("Header der Datei ist kein gueltiges JSON: " + e.getOriginalMessage(), e);
        }
        if (wrapper == null || wrapper.meta() == null) {
            throw new DictionaryImportException("Erste Zeile enthaelt keinen _meta-Header");
        }
        final DictionaryFileMeta meta = wrapper.meta();
        if (meta.formatVersion() != SUPPORTED_FORMAT_VERSION) {
            throw new DictionaryImportException("Nicht unterstuetzte format_version " + meta.formatVersion()
                    + " (erwartet: " + SUPPORTED_FORMAT_VERSION + ")");
        }
        return meta;
    }

    /**
     * Parses one word line.
     *
     * @param line a data line
     * @return the mapped word
     * @throws DictionaryImportException if the line is defective
     */
    public DictionaryFileWord parseWord(final String line) {
        final DictionaryFileWord word;
        try {
            word = mapper.readValue(line, DictionaryFileWord.class);
        } catch (JsonProcessingException e) {
            throw new DictionaryImportException("Defekte Zeile: " + e.getOriginalMessage(), e);
        }
        if (word == null || word.word() == null || word.word().isEmpty()) {
            throw new DictionaryImportException("Defekte Zeile: Feld word fehlt");
        }
        return word;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record MetaLine(@JsonProperty("_meta") DictionaryFileMeta meta) {
    }
}
