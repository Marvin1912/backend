package com.marvin.vocabulary.dictionaryapi;

import com.marvin.vocabulary.dto.DictionaryEntry;
import com.marvin.vocabulary.dto.License;
import com.marvin.vocabulary.dto.Meaning;
import com.marvin.vocabulary.dto.MeaningTranslation;
import com.marvin.vocabulary.dto.Phonetic;
import com.marvin.vocabulary.dto.Word;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;

/**
 * Converts words loaded from the local dictionary into the {@link DictionaryEntry} API contract.
 */
final class DictionaryEntryMapper {

    private static final License LICENSE = new License("CC BY-SA 4.0", "https://creativecommons.org/licenses/by-sa/4.0/");
    private static final String SOURCE_URL = "https://en.wiktionary.org/wiki/";

    private DictionaryEntryMapper() {
    }

    static List<DictionaryEntry> map(final List<LookupWord> words) {
        return words.stream().map(DictionaryEntryMapper::mapWord).toList();
    }

    private static DictionaryEntry mapWord(final LookupWord word) {
        final List<Meaning> meanings = word.entries().stream()
                .filter(entry -> !entry.senses().isEmpty())
                .map(DictionaryEntryMapper::mapMeaning)
                .toList();
        final List<String> ipas = word.entries().stream()
                .map(LookupEntry::ipa)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        final List<Phonetic> phonetics = ipas.stream().map(ipa -> new Phonetic(ipa, null, null, null)).toList();
        final String encoded = URLEncoder.encode(word.word(), StandardCharsets.UTF_8).replace("+", "%20");
        return new DictionaryEntry(
                word.word(),
                ipas.isEmpty() ? null : ipas.get(0),
                phonetics,
                meanings,
                LICENSE,
                List.of(SOURCE_URL + encoded),
                word.article()
        );
    }

    private static Meaning mapMeaning(final LookupEntry entry) {
        final List<Word> definitions = entry.senses().stream()
                .map(sense -> new Word(sense.gloss(), sense.example(), List.of(), List.of()))
                .toList();
        final List<MeaningTranslation> translations = entry.translations().stream()
                .map(translation -> new MeaningTranslation(translation.germanWord(), translation.senseHint(), translation.tags()))
                .toList();
        return new Meaning(PartOfSpeechMapper.toWiktionary(entry.pos()), definitions, List.of(), List.of(), translations);
    }
}
