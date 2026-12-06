package com.marvin.vocabulary.controller;

import static org.mockito.Mockito.when;

import com.marvin.vocabulary.dictionaryimport.DictionaryImportService;
import com.marvin.vocabulary.dictionaryimport.DictionaryImportStatus;
import com.marvin.vocabulary.dictionaryimport.ImportState;
import com.marvin.vocabulary.dictionaryimport.StartResult;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.reactive.server.WebTestClient;

@ExtendWith(MockitoExtension.class)
class DictionaryImportControllerTest {

    @Mock
    private DictionaryImportService service;

    @InjectMocks
    private DictionaryImportController controller;

    private WebTestClient webTestClient;

    @BeforeEach
    void setUp() {
        webTestClient = WebTestClient.bindToController(controller).build();
    }

    @Test
    void postShouldReturnAcceptedWhenStarted() {
        when(service.start(false)).thenReturn(StartResult.STARTED);

        webTestClient.post().uri("/vocabulary/dictionary/import").exchange().expectStatus().isAccepted();
    }

    @Test
    void postShouldPassForceFlag() {
        when(service.start(true)).thenReturn(StartResult.STARTED);

        webTestClient.post().uri("/vocabulary/dictionary/import?force=true").exchange().expectStatus().isAccepted();
    }

    @Test
    void postShouldReturnConflictWhenRunning() {
        when(service.start(false)).thenReturn(StartResult.ALREADY_RUNNING);

        webTestClient.post().uri("/vocabulary/dictionary/import").exchange().expectStatus().isEqualTo(409);
    }

    @Test
    void postShouldReturnConflictWhenDataPresent() {
        when(service.start(false)).thenReturn(StartResult.DATA_PRESENT);

        webTestClient.post().uri("/vocabulary/dictionary/import").exchange().expectStatus().isEqualTo(409);
    }

    @Test
    void getShouldReturnStatus() {
        when(service.status()).thenReturn(new DictionaryImportStatus(ImportState.DONE, Instant.parse("2026-12-06T10:00:00Z"),
                Instant.parse("2026-12-06T10:05:00Z"), 7, 1, null, 1, "abc", Instant.parse("2026-12-06T00:00:00Z"), 7L));

        webTestClient.get().uri("/vocabulary/dictionary/import").exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.state").isEqualTo("DONE")
                .jsonPath("$.wordsImported").isEqualTo(7)
                .jsonPath("$.skippedLines").isEqualTo(1)
                .jsonPath("$.formatVersion").isEqualTo(1)
                .jsonPath("$.sourceSha256").isEqualTo("abc");
    }
}
