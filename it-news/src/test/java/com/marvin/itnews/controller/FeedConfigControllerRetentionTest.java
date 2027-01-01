package com.marvin.itnews.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.marvin.itnews.dto.FeedSourceDTO;
import com.marvin.itnews.service.FeedConfigService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.security.reactive.ReactiveSecurityAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;

/**
 * Verifies the validation and deserialization of the optional {@code retentionDays} field.
 */
@WebFluxTest(
        controllers = FeedConfigController.class,
        excludeAutoConfiguration = ReactiveSecurityAutoConfiguration.class
)
class FeedConfigControllerRetentionTest {

    private static final String BODY = "{\"name\":\"Feed\",\"url\":\"https://example.com/rss\",\"category\":\"Java\",\"active\":true%s}";

    @Autowired
    private WebTestClient webTestClient;

    @MockitoBean
    private FeedConfigService feedConfigService;

    @ParameterizedTest
    @ValueSource(ints = {0, 366})
    void retentionDaysOutOfRangeIsRejected(int retentionDays) {
        post(BODY.formatted(",\"retentionDays\":" + retentionDays))
                .expectStatus().isBadRequest()
                .expectBody(String.class)
                .value(body -> assertThat(body).contains("retentionDays"));

        verifyNoInteractions(feedConfigService);
    }

    @Test
    void bodyWithoutRetentionDaysIsAccepted() {
        assertThat(createdWith(BODY.formatted("")).retentionDays()).isNull();
    }

    @Test
    void retentionDaysIsDeserialized() {
        assertThat(createdWith(BODY.formatted(",\"retentionDays\":365")).retentionDays()).isEqualTo(365);
    }

    private FeedSourceDTO createdWith(String json) {
        when(feedConfigService.createFeedConfig(any()))
                .thenReturn(new FeedSourceDTO(1, "Feed", "https://example.com/rss", "Java", true, 7));

        post(json).expectStatus().isCreated();

        final ArgumentCaptor<FeedSourceDTO> captor = ArgumentCaptor.forClass(FeedSourceDTO.class);
        verify(feedConfigService).createFeedConfig(captor.capture());
        return captor.getValue();
    }

    private WebTestClient.ResponseSpec post(String json) {
        return webTestClient.post()
                .uri("/it-news/feeds/")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(json)
                .exchange();
    }
}
