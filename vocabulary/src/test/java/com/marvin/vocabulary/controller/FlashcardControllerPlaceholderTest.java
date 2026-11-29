package com.marvin.vocabulary.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.generated.deepl.api.TranslateTextApi;
import com.generated.deepl.model.SourceLanguageText;
import com.generated.deepl.model.TargetLanguageText;
import com.generated.deepl.model.TranslateText200Response;
import com.generated.deepl.model.TranslateText200ResponseTranslationsInner;
import com.marvin.vocabulary.dictionaryapi.DictionaryClient;
import com.marvin.vocabulary.dto.Translation;
import com.marvin.vocabulary.service.FlashcardService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class FlashcardControllerPlaceholderTest {

    @Mock
    private DictionaryClient dictionaryClient;
    @Mock
    private FlashcardService flashcardService;
    @Mock
    private TranslateTextApi translateTextApi;
    @InjectMocks
    private FlashcardController flashcardController;

    private void stubResponse(final String text) {
        final TranslateText200ResponseTranslationsInner item = new TranslateText200ResponseTranslationsInner();
        item.setText(text);
        final TranslateText200Response response = new TranslateText200Response();
        response.setTranslations(List.of(item));
        when(translateTextApi.translateText(any())).thenReturn(Mono.just(response));
    }

    @Test
    void getTranslationShouldAbbreviateGermanPlaceholdersWhenWordHasPlaceholder() {
        stubResponse("jemandem/etwas ausweichen");

        StepVerifier.create(flashcardController.getTranslation("to dodge sb./sth.", "ctx", "verb",
                        SourceLanguageText.EN, TargetLanguageText.DE))
                .expectNext(new Translation("jdm./etw. ausweichen"))
                .verifyComplete();
    }

    @Test
    void getTranslationShouldLeaveTranslationUntouchedWithoutPlaceholder() {
        stubResponse("etwas tun");

        StepVerifier.create(flashcardController.getTranslation("do", "ctx", "verb",
                        SourceLanguageText.EN, TargetLanguageText.DE))
                .expectNext(new Translation("etwas tun"))
                .verifyComplete();
    }

    @Test
    void getTranslationShouldLeaveTranslationUntouchedForNonGermanTarget() {
        stubResponse("something to do");

        StepVerifier.create(flashcardController.getTranslation("sth. looms", "ctx", "verb",
                        SourceLanguageText.EN, TargetLanguageText.FR))
                .expectNext(new Translation("something to do"))
                .verifyComplete();
    }
}
