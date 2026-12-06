package com.marvin.vocabulary.suggestion;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.marvin.vocabulary.dto.WordSuggestion;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class WordSuggestionServiceTest {

    private static final List<WordSuggestion> RESULT = List.of(new WordSuggestion("house", List.of("noun", "verb")));

    @Mock
    private WordSuggestionRepository repository;

    @InjectMocks
    private WordSuggestionService service;

    @Test
    void shouldTrimPrefixAndUseDefaultLimit() {
        when(repository.findSuggestions("ho", 10)).thenReturn(RESULT);

        StepVerifier.create(service.suggest("  ho  ", null)).expectNext(RESULT).verifyComplete();
    }

    @Test
    void shouldReturnEmptyListForPrefixShorterThanTwoCharacters() {
        StepVerifier.create(service.suggest(" h ", null)).expectNext(List.of()).verifyComplete();

        verifyNoInteractions(repository);
    }

    @Test
    void shouldReturnEmptyListForBlankPrefix() {
        StepVerifier.create(service.suggest("   ", 5)).expectNext(List.of()).verifyComplete();

        verifyNoInteractions(repository);
    }

    @Test
    void shouldCapLimitAtMaximum() {
        when(repository.findSuggestions("ho", 25)).thenReturn(RESULT);

        StepVerifier.create(service.suggest("ho", 1000)).expectNext(RESULT).verifyComplete();
    }

    @Test
    void shouldPassExplicitLimit() {
        when(repository.findSuggestions("ho", 3)).thenReturn(RESULT);

        StepVerifier.create(service.suggest("ho", 3)).expectNext(RESULT).verifyComplete();
    }

    @Test
    void shouldRejectLimitBelowOne() {
        StepVerifier.create(service.suggest("ho", 0)).expectError(InvalidSuggestionRequestException.class).verify();

        verify(repository, never()).findSuggestions(anyString(), anyInt());
    }

    @Test
    void shouldRejectUnsupportedCharacters() {
        StepVerifier.create(service.suggest("ho%", 10)).expectError(InvalidSuggestionRequestException.class).verify();
        StepVerifier.create(service.suggest("h_", 10)).expectError(InvalidSuggestionRequestException.class).verify();
        StepVerifier.create(service.suggest("a1", 10)).expectError(InvalidSuggestionRequestException.class).verify();
        StepVerifier.create(service.suggest("ho;--", 10)).expectError(InvalidSuggestionRequestException.class).verify();

        verifyNoInteractions(repository);
    }

    @Test
    void shouldAllowLettersSpacesHyphensAndApostrophes() {
        when(repository.findSuggestions("ice-cr", 10)).thenReturn(RESULT);
        when(repository.findSuggestions("ice cr", 10)).thenReturn(RESULT);
        when(repository.findSuggestions("don't", 10)).thenReturn(RESULT);
        when(repository.findSuggestions("café", 10)).thenReturn(RESULT);

        StepVerifier.create(service.suggest("ice-cr", null)).expectNext(RESULT).verifyComplete();
        StepVerifier.create(service.suggest("ice cr", null)).expectNext(RESULT).verifyComplete();
        StepVerifier.create(service.suggest("don't", null)).expectNext(RESULT).verifyComplete();
        StepVerifier.create(service.suggest("café", null)).expectNext(RESULT).verifyComplete();
    }

    @Test
    void shouldRunBlockingRepositoryCallOnBoundedElastic() {
        when(repository.findSuggestions("ho", 10)).thenAnswer(invocation -> {
            if (!Thread.currentThread().getName().startsWith("boundedElastic")) {
                throw new IllegalStateException("not on boundedElastic: " + Thread.currentThread().getName());
            }
            return RESULT;
        });

        StepVerifier.create(service.suggest("ho", null)).expectNext(RESULT).verifyComplete();
    }
}
