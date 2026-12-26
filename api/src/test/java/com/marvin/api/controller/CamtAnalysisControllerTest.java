package com.marvin.api.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.marvin.camt.model.book_entry.BookingEntryDTO;
import com.marvin.camt.model.book_entry.CreditDebitCodeDTO;
import com.marvin.camt.parser.CamtFileParser;
import com.marvin.camt.parser.DocumentUnmarshaller;
import com.marvin.costs.service.CamtImportStorageService;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.security.reactive.ReactiveSecurityAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.BodyInserters;
import reactor.core.publisher.Flux;

@WebFluxTest(
        controllers = CamtController.class,
        excludeAutoConfiguration = ReactiveSecurityAutoConfiguration.class
)
class CamtAnalysisControllerTest {

    private static final LocalDate DAY = LocalDate.of(2026, 3, 4);

    @Autowired
    private WebTestClient webTestClient;

    @MockitoBean
    private CamtFileParser camtFileParser;

    @MockitoBean
    private DocumentUnmarshaller documentUnmarshaller;

    @MockitoBean
    private CamtImportStorageService camtImportStorageService;

    @Test
    void bookingWithoutRecipientNameIsShownWithPlaceholder() throws Exception {
        when(camtFileParser.unzipFile(any())).thenReturn(Flux.just(new ByteArrayOutputStream()));
        when(documentUnmarshaller.unmarshallFile(any())).thenReturn(Flux.just(new BookingEntryDTO(
                CreditDebitCodeDTO.DBIT, "Test", BigDecimal.ONE, DAY, DAY.withDayOfMonth(1),
                "Erika   Muster", null, null, null, null)));

        final MultipartBodyBuilder body = new MultipartBodyBuilder();
        body.part("file", "zip".getBytes()).filename("statement.zip").contentType(MediaType.APPLICATION_OCTET_STREAM);

        webTestClient.post()
                .uri("/camt-entries")
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(BodyInserters.fromMultipartData(body.build()))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.bookingsPerMonth[0].usualBookings[0].creditName").isEqualTo("n/a")
                .jsonPath("$.bookingsPerMonth[0].usualBookings[0].debitName").isEqualTo("Erika Muster")
                .jsonPath("$.bookingsPerMonth[0].usualBookings[0].bankReference").doesNotExist();
    }
}
