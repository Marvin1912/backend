package com.marvin.vocabulary.dictionaryimport;

import java.time.Instant;

/**
 * Snapshot of the import progress.
 *
 * @param state current state
 * @param startedAt start of the last import, null if none ran yet
 * @param finishedAt end of the last import, null while running
 * @param wordsImported number of words read and handed to the database so far
 * @param skippedLines number of defective lines skipped
 * @param error error message of a failed import
 * @param formatVersion format version from the file header
 * @param sourceSha256 source checksum from the file header
 * @param generatedAt generation time from the file header
 * @param headerWordCount word count announced in the file header
 */
public record DictionaryImportStatus(
        ImportState state,
        Instant startedAt,
        Instant finishedAt,
        long wordsImported,
        long skippedLines,
        String error,
        Integer formatVersion,
        String sourceSha256,
        Instant generatedAt,
        Long headerWordCount
) {
}
