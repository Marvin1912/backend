package com.marvin.vocabulary.suggestion;

import com.marvin.vocabulary.dto.WordSuggestion;
import java.util.List;

/**
 * Reads search suggestions from the local dictionary. Calls block.
 */
public interface WordSuggestionRepository {

    /**
     * Finds suggestable words starting with the prefix, best first.
     *
     * @param prefix the trimmed prefix as typed
     * @param limit maximum number of results
     * @return the suggestions, ranked
     */
    List<WordSuggestion> findSuggestions(String prefix, int limit);
}
