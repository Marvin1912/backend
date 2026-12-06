package com.marvin.vocabulary.controller;

import com.marvin.vocabulary.dto.WordSuggestion;
import com.marvin.vocabulary.suggestion.InvalidSuggestionRequestException;
import com.marvin.vocabulary.suggestion.WordSuggestionService;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

/**
 * Search suggestions from the local dictionary while typing an English word.
 */
@RestController
@RequestMapping("/vocabulary/words/suggestions")
@RequiredArgsConstructor
public class WordSuggestionController {

    private final WordSuggestionService service;

    /**
     * Suggests words starting with the prefix.
     *
     * @param prefix the typed text
     * @param limit maximum number of results (default 10, maximum 25)
     * @return the suggestions, best first
     */
    @GetMapping
    public Mono<List<WordSuggestion>> suggestions(@RequestParam final String prefix, @RequestParam(required = false) final Integer limit) {
        return service.suggest(prefix, limit);
    }

    /**
     * Maps invalid requests to 400.
     *
     * @param exception the validation failure
     * @return the error body
     */
    @ExceptionHandler
    public ResponseEntity<Map<String, String>> handleInvalidRequest(final InvalidSuggestionRequestException exception) {
        return ResponseEntity.badRequest().body(Map.of("type", "INVALID_SUGGESTION_REQUEST", "message", exception.getMessage()));
    }
}
