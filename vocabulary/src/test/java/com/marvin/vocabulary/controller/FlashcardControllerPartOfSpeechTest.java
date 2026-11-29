package com.marvin.vocabulary.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.generated.deepl.api.TranslateTextApi;
import com.generated.deepl.model.SourceLanguageText;
import com.generated.deepl.model.TargetLanguageText;
import com.generated.deepl.model.TranslateText200Response;
import com.generated.deepl.model.TranslateText200ResponseTranslationsInner;
import com.generated.deepl.model.TranslateTextRequest;
import com.marvin.vocabulary.dictionaryapi.DictionaryClient;
import com.marvin.vocabulary.dto.Translation;
import com.marvin.vocabulary.service.FlashcardService;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class FlashcardControllerPartOfSpeechTest {

    @Mock
    private DictionaryClient dictionaryClient;
    @Mock
    private FlashcardService flashcardService;
    @Mock
    private TranslateTextApi translateTextApi;
    @InjectMocks
    private FlashcardController flashcardController;
    private WebTestClient webTestClient;

    @BeforeEach
    void setUp() {
        webTestClient = WebTestClient.bindToController(flashcardController).build();
    }

    private void stubResponse(final String text) {
        final TranslateText200ResponseTranslationsInner item = new TranslateText200ResponseTranslationsInner();
        item.setText(text);
        final TranslateText200Response response = new TranslateText200Response();
        response.setTranslations(List.of(item));
        when(translateTextApi.translateText(any())).thenReturn(Mono.just(response));
    }

    private TranslateTextRequest captureRequest() {
        final ArgumentCaptor<TranslateTextRequest> captor = ArgumentCaptor.forClass(TranslateTextRequest.class);
        verify(translateTextApi).translateText(captor.capture());
        return captor.getValue();
    }

    @Test
    void getTranslationShouldPrefixNounWithArticle() {
        stubResponse("die Fledermaus");

        StepVerifier.create(flashcardController.getTranslation("bat", "A flying mammal.", "noun",
                        SourceLanguageText.EN, TargetLanguageText.DE))
                .expectNext(new Translation("die Fledermaus"))
                .verifyComplete();

        final TranslateTextRequest request = captureRequest();
        assertEquals(List.of("the bat"), request.getText());
        assertEquals("A flying mammal.", request.getContext());
    }

    @Test
    void getTranslationShouldPrefixVerbWithTo() {
        stubResponse("einreichen");

        StepVerifier.create(flashcardController.getTranslation("file", "To submit a formal document.", "verb",
                        SourceLanguageText.EN, TargetLanguageText.DE))
                .expectNext(new Translation("einreichen"))
                .verifyComplete();

        assertEquals(List.of("to file"), captureRequest().getText());
    }

    @Test
    void getTranslationOverHttpShouldUsePartOfSpeechParam() {
        stubResponse("anstoßen");

        webTestClient.get()
                .uri("/vocabulary/flashcards/translations?word=toast&context=ctx&partOfSpeech=verb")
                .exchange()
                .expectStatus().isOk()
                .expectBodyList(Translation.class)
                .isEqualTo(List.of(new Translation("anstoßen")));

        assertEquals(List.of("to toast"), captureRequest().getText());
    }

    @Test
    void getTranslationWithoutPartOfSpeechShouldKeepBareWord() {
        stubResponse("Hallo");

        webTestClient.get()
                .uri("/vocabulary/flashcards/translations?word=hello&context=greeting")
                .exchange()
                .expectStatus().isOk();

        assertEquals(List.of("hello"), captureRequest().getText());
    }
}
