package com.marvin.vocabulary.dictionaryimport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DictionaryFileParserTest {

    private final DictionaryFileParser parser = new DictionaryFileParser();

    static List<String> fixtureLines() throws IOException {
        try (InputStream in = DictionaryFileParserTest.class.getResourceAsStream("/dictionary/expected-output.jsonl")) {
            return new ArrayList<>(List.of(new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n")));
        }
    }

    @Test
    void parseMetaShouldReadHeaderOfContractFixture() throws IOException {
        final DictionaryFileMeta meta = parser.parseMeta(fixtureLines().get(0));

        assertEquals(1, meta.formatVersion());
        assertEquals("sample-input.jsonl", meta.sourceFile());
        assertEquals("a2d88daec65f699a0d3a246008856934f31b38be698342277820f1d95e803ab6", meta.sourceSha256());
        assertEquals("2026-12-06T00:00:00Z", meta.generatedAt().toString());
        assertEquals(7, meta.wordCount());
    }

    @Test
    void parseMetaShouldRejectUnsupportedFormatVersion() {
        final String line = "{\"_meta\": {\"format_version\": 2, \"word_count\": 1}}";

        final DictionaryImportException ex = assertThrows(DictionaryImportException.class, () -> parser.parseMeta(line));

        assertTrue(ex.getMessage().contains("format_version"));
        assertTrue(ex.getMessage().contains("2"));
    }

    @Test
    void parseMetaShouldRejectLineWithoutMeta() {
        assertThrows(DictionaryImportException.class, () -> parser.parseMeta("{\"word\": \"house\"}"));
    }

    @Test
    void parseMetaShouldRejectInvalidJson() {
        assertThrows(DictionaryImportException.class, () -> parser.parseMeta("not json"));
    }

    @Test
    void parseWordShouldMapHouseFromContractFixture() throws IOException {
        final DictionaryFileWord house = fixtureLines().stream()
                .skip(1).map(parser::parseWord).filter(w -> "house".equals(w.word())).findFirst().orElseThrow();

        assertEquals("a", house.article());
        assertTrue(house.suggestable());
        assertEquals(6, house.translationCount());
        assertEquals(4, house.translationLangCount());
        assertEquals(4, house.senseCount());
        assertNull(house.frequency());
        assertEquals(2, house.entries().size());

        final DictionaryFileEntry noun = house.entries().get(0);
        assertEquals("noun", noun.pos());
        assertEquals("/haʊ̯s/", noun.ipa());
        assertNull(noun.etymology());
        assertEquals(3, noun.senses().size());
        assertEquals("This is my house and my family's ancestral home.", noun.senses().get(0).example());
        assertEquals(List.of("Hong-Kong", "countable"), noun.senses().get(1).tags());
        assertEquals("Haus", noun.translationsDe().get(0).word());
        assertEquals("human abode", noun.translationsDe().get(0).sense());
        assertEquals(List.of("neuter"), noun.translationsDe().get(0).tags());
    }

    @Test
    void parseWordShouldMapAllFixtureLines() throws IOException {
        final List<DictionaryFileWord> words = fixtureLines().stream().skip(1).map(parser::parseWord).toList();

        assertEquals(7, words.size());
        assertEquals("FBI", words.get(0).word());
        assertFalse(words.get(0).suggestable());
        assertNull(words.get(0).article());
        assertEquals("an", words.get(3).article());
    }

    @Test
    void parseWordShouldTreatMissingListsAsEmpty() {
        final DictionaryFileWord word = parser.parseWord("{\"word\": \"x\", \"suggestable\": false, \"entries\": [{\"pos\": \"noun\"}]}");

        assertEquals(1, word.entries().size());
        assertTrue(word.entries().get(0).senses().isEmpty());
        assertTrue(word.entries().get(0).translationsDe().isEmpty());
    }

    @Test
    void parseWordShouldIgnoreUnknownFields() {
        final DictionaryFileWord word = parser.parseWord("{\"word\": \"x\", \"future_field\": 1, \"entries\": []}");

        assertEquals("x", word.word());
    }

    @Test
    void parseWordShouldRejectInvalidJson() {
        assertThrows(DictionaryImportException.class, () -> parser.parseWord("{broken"));
    }

    @Test
    void parseWordShouldRejectLineWithoutWord() {
        assertThrows(DictionaryImportException.class, () -> parser.parseWord("{\"entries\": []}"));
    }

    @Test
    void parseWordShouldAcceptWhitespaceOnlyWord() {
        // the real kaikki file contains the entry " " (vaporwave spacing)
        assertEquals(" ", parser.parseWord("{\"word\": \" \", \"entries\": []}").word());
    }

    @Test
    void parseWordShouldRejectEmptyWord() {
        assertThrows(DictionaryImportException.class, () -> parser.parseWord("{\"word\": \"\", \"entries\": []}"));
    }

    @Test
    void openShouldReadGzipFile(@TempDir final Path dir) throws IOException {
        final Path file = dir.resolve("dict.jsonl.gz");
        TestFiles.writeGzip(file, "line1\nline2\n");

        try (BufferedReader reader = DictionaryFileParser.open(file)) {
            assertEquals("line1", reader.readLine());
            assertEquals("line2", reader.readLine());
            assertNull(reader.readLine());
        }
    }

    @Test
    void openShouldReadConcatenatedGzipMembers(@TempDir final Path dir) throws IOException {
        final Path file = dir.resolve("dict.jsonl.gz");
        Files.write(file, TestFiles.concat(TestFiles.gzip("header\n"), TestFiles.gzip("word\n")));

        try (BufferedReader reader = DictionaryFileParser.open(file)) {
            assertEquals("header", reader.readLine());
            assertEquals("word", reader.readLine());
        }
    }
}
