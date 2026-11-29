package com.marvin.vocabulary.dictionaryapi;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Derives the dictionary lookup term from a flashcard front by removing English placeholder notation such as {@code sb.} or {@code sth.}.
 */
public final class LookupTermNormalizer {

    private static final Set<String> PLACEHOLDERS = Set.of(
            "sb./sth.", "sb.", "sth.", "sb's", "sb.'s", "sth's", "somebody", "something", "someone", "oneself", "one's"
    );
    private static final List<String> LEADING_WORDS = List.of("to", "a", "an", "the");

    private LookupTermNormalizer() {
    }

    /**
     * Checks whether the given text contains at least one placeholder token.
     *
     * @param text the text to check, may be null
     * @return true if a placeholder token is present
     */
    public static boolean containsPlaceholder(final String text) {
        if (text == null) {
            return false;
        }
        return Arrays.stream(text.trim().split("\\s+")).anyMatch(token -> PLACEHOLDERS.contains(token.toLowerCase(Locale.ROOT)));
    }

    /**
     * Normalizes a flashcard front to a dictionary lookup term.
     *
     * @param word the original word, may be null
     * @return the normalized term, empty if nothing remains
     */
    public static String normalize(final String word) {
        if (word == null) {
            return "";
        }
        final List<String> tokens = Arrays.stream(word.trim().split("\\s+"))
                .filter(token -> !token.isEmpty())
                .filter(token -> !PLACEHOLDERS.contains(token.toLowerCase(Locale.ROOT)))
                .collect(Collectors.toList());
        if (tokens.size() > 1 && LEADING_WORDS.contains(tokens.get(0).toLowerCase(Locale.ROOT))) {
            tokens.remove(0);
        }
        return String.join(" ", tokens);
    }
}
