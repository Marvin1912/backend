package com.marvin.vocabulary.dictionaryapi;

import java.util.Locale;
import java.util.Map;

/**
 * Maps kaikki part-of-speech codes to the Wiktionary headings that the former Wiktionary API delivered.
 */
public final class PartOfSpeechMapper {

    private static final Map<String, String> MAPPING = Map.ofEntries(
            Map.entry("noun", "Noun"),
            Map.entry("verb", "Verb"),
            Map.entry("adj", "Adjective"),
            Map.entry("adv", "Adverb"),
            Map.entry("prep", "Preposition"),
            Map.entry("name", "Proper noun"),
            Map.entry("phrase", "Phrase"),
            Map.entry("prep_phrase", "Prepositional phrase"),
            Map.entry("intj", "Interjection"),
            Map.entry("pron", "Pronoun"),
            Map.entry("conj", "Conjunction"),
            Map.entry("det", "Determiner"),
            Map.entry("num", "Numeral"),
            Map.entry("article", "Article"),
            Map.entry("particle", "Particle"),
            Map.entry("prefix", "Prefix"),
            Map.entry("suffix", "Suffix"),
            Map.entry("proverb", "Proverb"),
            Map.entry("contraction", "Contraction"),
            Map.entry("symbol", "Symbol"),
            Map.entry("character", "Letter")
    );

    private PartOfSpeechMapper() {
    }

    /**
     * Converts a kaikki part of speech to the Wiktionary heading. Unknown values get an upper-case first letter and underscores replaced by spaces.
     *
     * @param kaikkiPos the kaikki value, may be null
     * @return the Wiktionary heading, null if the input is null
     */
    public static String toWiktionary(final String kaikkiPos) {
        if (kaikkiPos == null || kaikkiPos.isEmpty()) {
            return kaikkiPos;
        }
        final String known = MAPPING.get(kaikkiPos.toLowerCase(Locale.ROOT));
        if (known != null) {
            return known;
        }
        final String spaced = kaikkiPos.replace('_', ' ');
        return spaced.substring(0, 1).toUpperCase(Locale.ROOT) + spaced.substring(1);
    }
}
