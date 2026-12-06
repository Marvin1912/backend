package com.marvin.vocabulary.dictionaryapi;

import com.marvin.vocabulary.dto.DictionaryEntry;
import com.marvin.vocabulary.exceptions.InvalidWordException;
import com.marvin.vocabulary.exceptions.WordNotFoundException;
import java.util.List;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/**
 * Looks up words in the local kaikki dictionary.
 */
@Component
public class DictionaryClient {

    private final DictionaryRepository repository;

    public DictionaryClient(final DictionaryRepository repository) {
        this.repository = repository;
    }

    /**
     * Looks up a word, first with its normalized term and, for multi-word terms without a hit, with the first token.
     *
     * @param word the word or flashcard front
     * @return the dictionary entries, an error if the word is invalid or not found
     */
    public Mono<List<DictionaryEntry>> getWord(final String word) {
        if (word == null || word.trim().isEmpty()) {
            return Mono.error(new InvalidWordException(word));
        }

        final String term = LookupTermNormalizer.normalize(word);
        if (!term.matches("^[a-zA-Z\\s-]+$")) {
            return Mono.error(new InvalidWordException(word));
        }

        return Mono.fromCallable(() -> lookup(term, word)).subscribeOn(Schedulers.boundedElastic());
    }

    private List<DictionaryEntry> lookup(final String term, final String word) {
        List<LookupWord> found = repository.findByTerm(term);
        final String[] tokens = term.split("\\s+");
        if (found.isEmpty() && tokens.length > 1) {
            found = repository.findByTerm(tokens[0]);
        }
        if (found.isEmpty()) {
            throw new WordNotFoundException(word);
        }
        return DictionaryEntryMapper.map(found);
    }
}
