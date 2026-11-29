package com.marvin.vocabulary.service;

import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Abbreviates German placeholder words in a translation to the flashcard style ({@code jdm.}, {@code jdn.}, {@code jds.}, {@code jd.},
 * {@code etw.}).
 */
public final class GermanPlaceholderAbbreviator {

    private static final Map<String, String> ABBREVIATIONS = Map.of(
            "jemandem", "jdm.",
            "jemanden", "jdn.",
            "jemandes", "jds.",
            "jemand", "jd.",
            "etwas", "etw."
    );
    private static final Pattern WORDS = Pattern.compile("(?<!\\p{L})(jemandem|jemanden|jemandes|jemand|etwas)(?!\\p{L})",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private GermanPlaceholderAbbreviator() {
    }

    /**
     * Replaces whole-word placeholders by their abbreviations and collapses doubled dots.
     *
     * @param text the German translation, may be null
     * @return the abbreviated text
     */
    public static String abbreviate(final String text) {
        if (text == null) {
            return null;
        }
        final Matcher matcher = WORDS.matcher(text);
        final String replaced = matcher.replaceAll(match -> ABBREVIATIONS.get(match.group(1).toLowerCase(Locale.ROOT)));
        return replaced.replace("..", ".");
    }
}
