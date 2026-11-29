package com.marvin.vocabulary.service;

import java.util.Locale;

/**
 * Builds the text sent to DeepL for a word, prefixing it according to its part of speech so that DeepL picks the matching sense.
 */
public final class TranslationTextBuilder {

    private static final String NOUN = "noun";
    private static final String VERB = "verb";
    private static final String NOUN_PREFIX = "the ";
    private static final String VERB_PREFIX = "to ";
    private static final String[] ARTICLES = {"the ", "a ", "an "};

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
        final String trimmed = word.trim();
        final String pos = partOfSpeech == null ? "" : partOfSpeech.trim().toLowerCase(Locale.ROOT);
        final String lower = trimmed.toLowerCase(Locale.ROOT);

        if (NOUN.equals(pos)) {
            return startsWithArticle(lower) ? trimmed : NOUN_PREFIX + trimmed;
        }
        if (VERB.equals(pos)) {
            return lower.startsWith(VERB_PREFIX) ? trimmed : VERB_PREFIX + trimmed;
        }
        return trimmed;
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
