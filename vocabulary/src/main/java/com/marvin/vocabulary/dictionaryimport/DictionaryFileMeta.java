package com.marvin.vocabulary.dictionaryimport;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;

/**
 * Header of the preprocessed dictionary file (first line, key {@code _meta}).
 *
 * @param formatVersion version of the file format
 * @param sourceFile name of the kaikki source file
 * @param sourceSha256 SHA-256 of the kaikki source file
 * @param generatedAt generation time of the file
 * @param wordCount number of word lines following the header
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record DictionaryFileMeta(
        @JsonProperty("format_version") int formatVersion,
        @JsonProperty("source_file") String sourceFile,
        @JsonProperty("source_sha256") String sourceSha256,
        @JsonProperty("generated_at") Instant generatedAt,
        @JsonProperty("word_count") long wordCount
) {
}
