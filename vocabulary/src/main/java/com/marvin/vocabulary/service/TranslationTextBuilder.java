package com.marvin.vocabulary.service;

import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Builds the text sent to DeepL for a word, prefixing it according to its part of speech so that DeepL picks the matching sense.
 */
public final class TranslationTextBuilder {

    private static final String NOUN = "noun";
    private static final String VERB = "verb";
    private static final String NOUN_PREFIX = "the ";
    private static final String VERB_PREFIX = "to ";
    private static final String[] ARTICLES = {"the ", "a ", "an "};

    private static final Map<String, String> EXPANSIONS = Map.of(
            "sb./sth.", "somebody/something",
            "sb.'s", "somebody's",
            "sb's", "somebody's",
            "sth's", "something's",
            "sb.", "somebody",
            "sth.", "something"
    );
    private static final String[] SUBJECT_PLACEHOLDERS = {"somebody", "something", "someone"};

    private TranslationTextBuilder() {
    }

    /**
     * Builds the DeepL text for the given word and part of speech.
     *
     * <p>Nouns are prefixed with {@code the } unless they already start with an English article, verbs are prefixed with {@code to } unless
     * they already start with it. Any other (or missing) part of speech returns the trimmed word unchanged.
     *
     * @param word         the word to translate
     * @param partOfSpeech the part of speech, may be null or blank
     * @return the text to send to DeepL
     */
    public static String build(final String word, final String partOfSpeech) {
        final String trimmed = expandPlaceholders(word.trim());
        final String pos = partOfSpeech == null ? "" : partOfSpeech.trim().toLowerCase(Locale.ROOT);
        final String lower = trimmed.toLowerCase(Locale.ROOT);

        if (startsWithSubjectPlaceholder(lower)) {
            return trimmed;
        }
        if (NOUN.equals(pos)) {
            return startsWithArticle(lower) ? trimmed : NOUN_PREFIX + trimmed;
        }
        if (VERB.equals(pos)) {
            return lower.startsWith(VERB_PREFIX) ? trimmed : VERB_PREFIX + trimmed;
        }
        return trimmed;
    }

    private static String expandPlaceholders(final String text) {
        return Arrays.stream(text.split("\\s+"))
                .map(token -> EXPANSIONS.getOrDefault(token.toLowerCase(Locale.ROOT), token))
                .collect(Collectors.joining(" "));
    }

    private static boolean startsWithSubjectPlaceholder(final String lowerCaseWord) {
        for (final String placeholder : SUBJECT_PLACEHOLDERS) {
            if (lowerCaseWord.equals(placeholder) || lowerCaseWord.startsWith(placeholder + " ")) {
                return true;
            }
        }
        return false;
    }

    private static boolean startsWithArticle(final String lowerCaseWord) {
        for (final String article : ARTICLES) {
            if (lowerCaseWord.startsWith(article)) {
                return true;
            }
        }
        return false;
    }
}
