package com.marvin.vocabulary.suggestion;

import com.marvin.vocabulary.dto.WordSuggestion;
import java.util.List;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/**
 * Validates suggestion requests and runs the blocking query on {@code boundedElastic}.
 */
@Service
@RequiredArgsConstructor
public class WordSuggestionService {

    static final int MIN_PREFIX_LENGTH = 2;
    static final int DEFAULT_LIMIT = 10;
    static final int MAX_LIMIT = 25;

    private static final Pattern ALLOWED_PREFIX = Pattern.compile("^[\\p{L}\\s'-]+$");

    private final WordSuggestionRepository repository;

    /**
     * Suggests words for a typed prefix.
     *
     * @param prefix the typed text, trimmed here
     * @param limit maximum number of results, default 10, capped at 25; null means default
     * @return the suggestions; empty for prefixes shorter than 2 characters; errors with {@link InvalidSuggestionRequestException} for invalid input
     */
    public Mono<List<WordSuggestion>> suggest(final String prefix, final Integer limit) {
        final String trimmed = prefix == null ? "" : prefix.trim();
        if (limit != null && limit < 1) {
            return Mono.error(new InvalidSuggestionRequestException("limit must be at least 1"));
        }
        if (trimmed.length() < MIN_PREFIX_LENGTH) {
            return Mono.just(List.of());
        }
        if (!ALLOWED_PREFIX.matcher(trimmed).matches()) {
            return Mono.error(new InvalidSuggestionRequestException("prefix contains unsupported characters"));
        }
        final int effectiveLimit = limit == null ? DEFAULT_LIMIT : Math.min(limit, MAX_LIMIT);
        return Mono.fromCallable(() -> repository.findSuggestions(trimmed, effectiveLimit)).subscribeOn(Schedulers.boundedElastic());
    }
}
