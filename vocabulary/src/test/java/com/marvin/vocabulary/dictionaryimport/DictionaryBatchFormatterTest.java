package com.marvin.vocabulary.dictionaryimport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.Test;

class DictionaryBatchFormatterTest {

    private final DictionaryFileParser parser = new DictionaryFileParser();

    private DictionaryBatchFormatter formatterWithFixture() throws IOException {
        final DictionaryBatchFormatter formatter = new DictionaryBatchFormatter();
        DictionaryFileParserTest.fixtureLines().stream().skip(1).map(parser::parseWord).forEach(formatter::add);
        return formatter;
    }

    @Test
    void shouldAssignSequentialWordIds() throws IOException {
        final CopyBatch batch = formatterWithFixture().drain();

        final String[] rows = batch.words().split("\n");
        assertEquals(7, rows.length);
        assertEquals("1\tFBI\t\\N\tfalse\t1\t1\t1\t\\N", rows[0]);
        assertEquals("5\thouse\ta\ttrue\t6\t4\t4\t\\N", rows[4]);
        assertEquals("4\thour\tan\ttrue\t6\t3\t2\t\\N", rows[3]);
    }

    @Test
    void shouldLinkEntriesToWordsWithGeneratedIds() throws IOException {
        final CopyBatch batch = formatterWithFixture().drain();

        final String[] rows = batch.entries().split("\n");
        assertEquals(8, rows.length);
        assertEquals("1\t1\tname\t/ˈɛf.biː.aɪ/\t\\N", rows[0]);
        assertEquals("5\t5\tnoun\t/haʊ̯s/\t\\N", rows[4]);
        assertEquals("6\t5\tverb\t/haʊz/\t\\N", rows[5]);
    }

    @Test
    void shouldLinkSensesWithTagArrays() throws IOException {
        final CopyBatch batch = formatterWithFixture().drain();

        final String[] rows = batch.senses().split("\n");
        assertEquals(11, rows.length);
        assertEquals("1\t1\tInitialism of Federal Bureau of Investigation.\t\\N\t{\"US\",\"abbreviation\",\"alt-of\",\"initialism\"}", rows[0]);
        assertEquals("7\t5\tAn apartment building within a public housing estate.\t\\N\t{\"Hong-Kong\",\"countable\"}", rows[6]);
        assertEquals("2\t2\tIt is better to have a small but certain advantage than a mere potential of a greater one.\t\\N\t{}", rows[1]);
    }

    @Test
    void shouldLinkTranslationsWithGermanWordHintAndTags() throws IOException {
        final CopyBatch batch = formatterWithFixture().drain();

        final String[] rows = batch.translations().split("\n");
        assertEquals("1\t1\tFBI\tFederal Bureau of Investigation\t{\"masculine\",\"neuter\"}", rows[0]);
        assertEquals("5\t5\tHaus\thuman abode\t{\"neuter\"}", rows[4]);
        assertEquals("3\t4\tUhr\tthe time\t{}", rows[2]);
    }

    @Test
    void drainShouldResetBuffersButKeepIdCounters() throws IOException {
        final DictionaryBatchFormatter formatter = formatterWithFixture();
        formatter.drain();
        assertEquals(0, formatter.bufferedWords());

        formatter.add(parser.parseWord("{\"word\": \"next\", \"suggestable\": true, \"entries\": [{\"pos\": \"noun\", \"senses\": [{\"gloss\": \"g\"}]}]}"));
        final CopyBatch batch = formatter.drain();

        assertEquals("8\tnext\t\\N\ttrue\t0\t0\t0\t\\N\n", batch.words());
        assertTrue(batch.entries().startsWith("9\t8\tnoun\t"));
        assertTrue(batch.senses().startsWith("12\t9\tg\t\\N\t\\N"));
        assertEquals("", batch.translations());
    }

    @Test
    void shouldCountBufferedWordsAndTotals() throws IOException {
        final DictionaryBatchFormatter formatter = formatterWithFixture();

        assertEquals(7, formatter.bufferedWords());
        assertEquals(7, formatter.totalWords());
    }

    @Test
    void shouldEscapeSpecialCharactersInTextColumns() {
        final DictionaryBatchFormatter formatter = new DictionaryBatchFormatter();
        final DictionaryFileWord word = new DictionaryFileWord("tab\there", null, false, 0, 0, 0, null,
                List.of(new DictionaryFileEntry("noun", null, null,
                        List.of(new DictionaryFileSense("gloss with \\ and\nnewline", null, List.of("a\"b"))), List.of())));
        formatter.add(word);

        final CopyBatch batch = formatter.drain();

        assertEquals("1\ttab\\there\t\\N\tfalse\t0\t0\t0\t\\N\n", batch.words());
        assertEquals("1\t1\tgloss with \\\\ and\\nnewline\t\\N\t{\"a\\\\\"b\"}\n", batch.senses());
    }

    @Test
    void shouldWriteFrequencyAsNumber() {
        final DictionaryBatchFormatter formatter = new DictionaryBatchFormatter();
        formatter.add(new DictionaryFileWord("x", null, false, 0, 0, 0, 5.25, List.of()));

        assertEquals("1\tx\t\\N\tfalse\t0\t0\t0\t5.25\n", formatter.drain().words());
    }
}
