package com.marvin.vocabulary.dictionaryimport;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class DictionaryCopyFormatterTest {

    @Test
    void textShouldEscapeBackslashTabNewlineAndCarriageReturn() {
        assertEquals("a\\\\b\\tc\\nd\\re", DictionaryCopyFormatter.text("a\\b\tc\nd\re"));
    }

    @Test
    void textShouldReturnNullMarkerForNull() {
        assertEquals("\\N", DictionaryCopyFormatter.text(null));
    }

    @Test
    void textShouldKeepLiteralBackslashNFromBeingReadAsNull() {
        assertEquals("\\\\N", DictionaryCopyFormatter.text("\\N"));
    }

    @Test
    void textShouldDropNulCharacters() {
        assertEquals("ab", DictionaryCopyFormatter.text("a\u0000b"));
    }

    @Test
    void textShouldKeepUnicode() {
        assertEquals("haʊ̯s Straße", DictionaryCopyFormatter.text("haʊ̯s Straße"));
    }

    @Test
    void arrayShouldReturnNullMarkerForNull() {
        assertEquals("\\N", DictionaryCopyFormatter.array(null));
    }

    @Test
    void arrayShouldReturnEmptyLiteralForEmptyList() {
        assertEquals("{}", DictionaryCopyFormatter.array(List.of()));
    }

    @Test
    void arrayShouldQuoteElements() {
        assertEquals("{\"countable\",\"Hong-Kong\"}", DictionaryCopyFormatter.array(List.of("countable", "Hong-Kong")));
    }

    @Test
    void arrayShouldEscapeQuotesAndBackslashesTwice() {
        // array literal: {"a\"b\\c"}; COPY text format doubles every backslash again
        assertEquals("{\"a\\\\\"b\\\\\\\\c\"}", DictionaryCopyFormatter.array(List.of("a\"b\\c")));
    }

    @Test
    void arrayShouldRepresentNullElementsAsQuotedNullWord() {
        assertEquals("{\"x\",NULL}", DictionaryCopyFormatter.array(Arrays.asList("x", null)));
    }

    @Test
    void arrayShouldEscapeTabsAndNewlinesForCopy() {
        assertEquals("{\"a\\tb\\nc\"}", DictionaryCopyFormatter.array(List.of("a\tb\nc")));
    }

    @Test
    void rowShouldJoinColumnsWithTabAndEndWithNewline() {
        assertEquals("1\tfoo\t\\N\n", DictionaryCopyFormatter.row("1", "foo", "\\N"));
    }
}
