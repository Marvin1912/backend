package com.marvin.vocabulary.controller;

import com.generated.deepl.api.TranslateTextApi;
import com.generated.deepl.model.SourceLanguageText;
import com.generated.deepl.model.TargetLanguageText;
import com.generated.deepl.model.TranslateText200ResponseTranslationsInner;
import com.generated.deepl.model.TranslateTextRequest;
import com.marvin.vocabulary.dictionaryapi.DictionaryClient;
import com.marvin.vocabulary.dictionaryapi.LookupTermNormalizer;
import com.marvin.vocabulary.dto.DictionaryEntry;
import com.marvin.vocabulary.dto.Flashcard;
import com.marvin.vocabulary.dto.Translation;
import com.marvin.vocabulary.exceptions.DictionaryApiException;
import com.marvin.vocabulary.exceptions.DictionaryServiceUnavailableException;
import com.marvin.vocabulary.exceptions.InvalidWordException;
import com.marvin.vocabulary.exceptions.RateLimitExceededException;
import com.marvin.vocabulary.exceptions.WordNotFoundException;
import com.marvin.vocabulary.model.FlashcardEntity;
import com.marvin.vocabulary.service.FlashcardService;
import com.marvin.vocabulary.service.GermanPlaceholderAbbreviator;
import com.marvin.vocabulary.service.TranslationTextBuilder;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/**
 * REST controller for managing vocabulary flashcards and translations. Provides endpoints for CRUD operations on flashcards, file operations, and translation
 * services via DeepL API.
 */
@Slf4j
@Validated
@RestController
@RequestMapping("/vocabulary")
public class FlashcardController {

    private static final String CSV_FILENAME = "Standard.csv";
    private static final String CSV_MEDIA_TYPE = "text/csv";

    private final DictionaryClient dictionaryClient;
    private final FlashcardService flashcardService;
    private final TranslateTextApi translateTextApi;

    /**
     * Constructs a new FlashcardController with required dependencies.
     *
     * @param dictionaryClient the dictionary service client
     * @param flashcardService the flashcard service
     * @param translateTextApi the translation API client
     */
    public FlashcardController(
            DictionaryClient dictionaryClient,
            FlashcardService flashcardService,
            TranslateTextApi translateTextApi
    ) {
        this.dictionaryClient = dictionaryClient;
        this.flashcardService = flashcardService;
        this.translateTextApi = translateTextApi;
    }

    /**
     * Converts a blocking operation to a reactive Mono running on bounded elastic scheduler.
     *
     * @param callable the blocking operation to execute
     * @param <T>      the return type
     * @return a Mono wrapping the callable result
     */
    private static <T> Mono<T> executeBlocking(Callable<T> callable) {
        return Mono.fromCallable(callable).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * Creates a standardized error response for exceptions.
     *
     * @param throwable the exception that occurred
     * @param message   the error message
     * @return a ResponseEntity with error details
     */
    private static ResponseEntity<Map<String, String>> createErrorResponse(Throwable throwable,
            String message) {
        log.error("Request processing failed", throwable);
        return ResponseEntity.internalServerError().body(
                Map.of(
                        "type", throwable.getClass().getSimpleName(),
                        "message", message
                )
        );
    }

    /**
     * Converts a FlashcardEntity to a Flashcard DTO.
     *
     * @param entity the entity to convert
     * @return the corresponding Flashcard DTO
     */
    private static Flashcard convertToDto(FlashcardEntity entity) {
        return new Flashcard(
                entity.getId(),
                entity.getDeck().getId(),
                entity.getDeck().getName(),
                entity.getAnkiId(),
                entity.getFront(),
                entity.getBack(),
                entity.getDescription(),
                entity.isUpdated()
        );
    }

    /**
     * Creates a TranslateTextRequest for the given parameters.
     *
     * @param word           the word to translate
     * @param context        the translation context
     * @param partOfSpeech   the optional part of speech used to prefix the word
     * @param sourceLanguage the source language
     * @param targetLanguage the target language
     * @return a configured TranslateTextRequest
     */
    private TranslateTextRequest createTranslationRequest(String word, String context, String partOfSpeech,
            SourceLanguageText sourceLanguage,
            TargetLanguageText targetLanguage) {
        final TranslateTextRequest request = new TranslateTextRequest();
        request.setText(List.of(TranslationTextBuilder.build(word, partOfSpeech)));
        request.setContext(context);
        request.setSourceLang(sourceLanguage);
        request.setTargetLang(targetLanguage);
        return request;
    }

    /**
     * Handles general exceptions in the controller.
     *
     * @param exception the exception that occurred
     * @return an error response
     */
    @ExceptionHandler
    public ResponseEntity<Map<String, String>> handleException(Exception exception) {
        return createErrorResponse(exception, exception.getMessage());
    }

    /**
     * Handles request body validation failures.
     *
     * @param exception the validation exception
     * @return a 400 Bad Request error response
     */
    @ExceptionHandler
    public ResponseEntity<Map<String, String>> handleWebExchangeBindException(
            WebExchangeBindException exception) {
        log.warn("Validation failed: {}", exception.getMessage());
        return ResponseEntity.badRequest().body(
                Map.of(
                        "type", "VALIDATION_FAILED",
                        "message", exception.getMessage()
                )
        );
    }

    /**
     * Handles WebClient response exceptions.
     *
     * @param exception the WebClient response exception
     * @return an error response
     */
    @ExceptionHandler
    public ResponseEntity<Map<String, String>> handleWebClientResponseException(
            WebClientResponseException exception) {
        return createErrorResponse(exception, exception.getResponseBodyAsString());
    }

    @ExceptionHandler
    public ResponseEntity<Map<String, String>> handleWordNotFoundException(
            WordNotFoundException ex) {
        log.warn("Word not found: {}", ex.getWord());
        return ResponseEntity.status(404).body(
                Map.of(
                        "type", "WORD_NOT_FOUND",
                        "message", ex.getMessage(),
                        "word", ex.getWord()
                )
        );
    }

    @ExceptionHandler
    public ResponseEntity<Map<String, String>> handleInvalidWordException(InvalidWordException ex) {
        log.warn("Invalid word provided: {}", ex.getWord());
        return ResponseEntity.badRequest().body(
                Map.of(
                        "type", "INVALID_WORD",
                        "message", ex.getMessage(),
                        "word", ex.getWord()
                )
        );
    }

    @ExceptionHandler
    public ResponseEntity<Map<String, String>> handleRateLimitExceededException(
            RateLimitExceededException ex) {
        log.warn("Rate limit exceeded");
        return ResponseEntity.status(429).body(
                Map.of(
                        "type", "RATE_LIMIT_EXCEEDED",
                        "message", ex.getMessage()
                )
        );
    }

    @ExceptionHandler
    public ResponseEntity<Map<String, String>> handleDictionaryServiceUnavailableException(
            DictionaryServiceUnavailableException ex) {
        log.error("Dictionary service unavailable");
        return ResponseEntity.status(503).body(
                Map.of(
                        "type", "SERVICE_UNAVAILABLE",
                        "message", ex.getMessage()
                )
        );
    }

    @ExceptionHandler
    public ResponseEntity<Map<String, String>> handleDictionaryApiException(
            DictionaryApiException ex) {
        log.error("Dictionary API error: {}", ex.getMessage());
        return ResponseEntity.status(ex.getStatusCode()).body(
                Map.of(
                        "type", ex.getErrorType(),
                        "message", ex.getMessage(),
                        "statusCode", String.valueOf(ex.getStatusCode())
                )
        );
    }

    /**
     * Retrieves dictionary information for a word passed as query parameter, which allows fronts containing slashes.
     *
     * @param word the word to look up
     * @return a Mono containing dictionary entries for the word
     */
    @GetMapping("/words")
    public Mono<List<DictionaryEntry>> getWordByQuery(@RequestParam String word) {
        return dictionaryClient.getWord(word);
    }

    /**
     * Retrieves dictionary information for a specific word.
     *
     * @param word the word to look up
     * @return a Mono containing dictionary entries for the word
     */
    @GetMapping("/words/{word}")
    public Mono<List<DictionaryEntry>> getWord(@PathVariable String word) {
        return dictionaryClient.getWord(word);
    }

    /**
     * Retrieves a specific flashcard by ID.
     *
     * @param id the flashcard ID
     * @return a Mono containing the flashcard or 404 if not found
     */
    @GetMapping("/flashcards/{id}")
    public Mono<ResponseEntity<Flashcard>> getFlashcard(@PathVariable int id) {
        FlashcardEntity flashcardEntity = flashcardService.get(id);

        if (flashcardEntity == null) {
            return Mono.just(ResponseEntity.notFound().build());
        }

        return Mono.just(convertToDto(flashcardEntity))
                .map(ResponseEntity::ok);
    }

    /**
     * Retrieves flashcards with optional filtering criteria.
     *
     * @param missing optional filter for missing flashcards
     * @param updated optional filter for updated status
     * @return a Flux of matching flashcards
     */
    @GetMapping("/flashcards")
    public Flux<Flashcard> getFlashcards(
            @RequestParam(required = false) String missing,
            @RequestParam(required = false) Boolean updated
    ) {
        return Flux.fromIterable(flashcardService.get(missing, updated))
                .map(FlashcardController::convertToDto);
    }

    /**
     * Streams all flashcards as a CSV file download using reactive back-pressure.
     *
     * <p>No {@code Content-Length} header is set because the total size is unknown upfront.</p>
     *
     * @return a Mono containing a streaming CSV file download response
     */
    @GetMapping("/flashcards/file")
    public Mono<ResponseEntity<Flux<DataBuffer>>> getFile() {
        final Flux<DataBuffer> csvStream = flashcardService.streamCsvFile();
        final ResponseEntity<Flux<DataBuffer>> response = ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(CSV_MEDIA_TYPE))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment")
                .header("filename", CSV_FILENAME)
                .body(csvStream);
        return Mono.just(response);
    }

    /**
     * Creates a new flashcard.
     *
     * @param flashcard the flashcard to create
     * @return a Mono with the created flashcard location response
     */
    @PostMapping("/flashcards")
    public Mono<ResponseEntity<Void>> addFlashcard(@RequestBody @Valid Flashcard flashcard) {
        return executeBlocking(() -> flashcardService.save(flashcard))
                .map(savedEntity -> ResponseEntity.created(
                        URI.create("/flashcards/" + savedEntity.getId())
                ).build());
    }

    /**
     * Updates an existing flashcard.
     *
     * @param flashcard the flashcard to update
     * @return a Mono with no content response
     */
    @PutMapping("/flashcards")
    public Mono<ResponseEntity<Void>> updateFlashcard(@RequestBody @Valid Flashcard flashcard) {
        return executeBlocking(() -> flashcardService.update(flashcard))
                .map(updateResult -> ResponseEntity.noContent().build());
    }

    /**
     * Translates a word using DeepL API.
     *
     * @param word           the word to translate
     * @param context        the translation context
     * @param partOfSpeech   the optional part of speech (noun, verb, ...) used to prefix the word for DeepL
     * @param sourceLanguage the source language (default: EN)
     * @param targetLanguage the target language (default: DE)
     * @return a Flux of translation results
     */
    @GetMapping("/flashcards/translations")
    public Flux<Translation> getTranslation(
            @RequestParam String word,
            @RequestParam String context,
            @RequestParam(required = false) String partOfSpeech,
            @RequestParam(defaultValue = "EN") SourceLanguageText sourceLanguage,
            @RequestParam(defaultValue = "DE") TargetLanguageText targetLanguage
    ) {
        final TranslateTextRequest translationRequest = createTranslationRequest(
                word, context, partOfSpeech, sourceLanguage, targetLanguage
        );

        return translateTextApi.translateText(translationRequest)
                .flatMapMany(translationResponse -> {
                    List<TranslateText200ResponseTranslationsInner> deepLTranslations = translationResponse.getTranslations();

                    if (deepLTranslations == null || deepLTranslations.isEmpty()) {
                        return Flux.empty();
                    }

                    final boolean abbreviate = TargetLanguageText.DE == targetLanguage && LookupTermNormalizer.containsPlaceholder(word);
                    return Flux.fromIterable(deepLTranslations)
                            .map(deepLTranslation -> new Translation(
                                    abbreviate ? GermanPlaceholderAbbreviator.abbreviate(deepLTranslation.getText()) : deepLTranslation.getText()));
                });
    }
}
