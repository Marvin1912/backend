package com.marvin.vocabulary.dictionaryimport;

import java.util.List;

/**
 * Formats values for the PostgreSQL {@code COPY ... FROM STDIN} text format.
 */
public final class DictionaryCopyFormatter {

    static final String NULL = "\\N";

    private DictionaryCopyFormatter() {
    }

    /**
     * Escapes a text value; null becomes the NULL marker. NUL characters are dropped as PostgreSQL cannot store them.
     *
     * @param value the raw value
     * @return the COPY text representation
     */
    public static String text(final String value) {
        if (value == null) {
            return NULL;
        }
        final StringBuilder sb = new StringBuilder(value.length() + 8);
        for (int i = 0; i < value.length(); i++) {
            appendEscaped(sb, value.charAt(i));
        }
        return sb.toString();
    }

    /**
     * Formats a list as PostgreSQL text array literal, escaped for COPY; null becomes the NULL marker.
     *
     * @param values the elements
     * @return the COPY text representation of the array
     */
    public static String array(final List<String> values) {
        if (values == null) {
            return NULL;
        }
        final StringBuilder literal = new StringBuilder("{");
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) {
                literal.append(',');
            }
            appendArrayElement(literal, values.get(i));
        }
        return text(literal.append('}').toString());
    }

    /**
     * Joins already formatted columns into one COPY row.
     *
     * @param columns the formatted columns
     * @return the row including the line terminator
     */
    public static String row(final String... columns) {
        return String.join("\t", columns) + "\n";
    }

    private static void appendArrayElement(final StringBuilder literal, final String element) {
        if (element == null) {
            literal.append("NULL");
            return;
        }
        literal.append('"');
        for (int i = 0; i < element.length(); i++) {
            final char c = element.charAt(i);
            if (c == '"' || c == '\\') {
                literal.append('\\');
            }
            literal.append(c);
        }
        literal.append('"');
    }

    private static void appendEscaped(final StringBuilder sb, final char c) {
        switch (c) {
            case '\\' -> sb.append("\\\\");
            case '\t' -> sb.append("\\t");
            case '\n' -> sb.append("\\n");
            case '\r' -> sb.append("\\r");
            case '\u0000' -> { }
            default -> sb.append(c);
        }
    }
}
