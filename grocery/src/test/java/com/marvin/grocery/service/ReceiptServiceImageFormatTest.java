package com.marvin.grocery.service;

import static org.mockito.Mockito.verifyNoInteractions;

import com.marvin.grocery.ocr.OcrProvider;
import com.marvin.grocery.ocr.UnsupportedImageFormatException;
import java.util.HexFormat;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
@DisplayName("ReceiptService image formats")
class ReceiptServiceImageFormatTest {

    @Mock
    private OcrProvider ocrProvider;

    @Mock
    private ReceiptPersistenceService persistenceService;

    @InjectMocks
    private ReceiptService receiptService;

    @Test
    @DisplayName("processAndSave rejects HEIC without calling the OCR provider")
    void processAndSave_Heic_IsRejected() {
        StepVerifier.create(receiptService.processAndSave(HexFormat.of().parseHex("000000186674797068656963")))
                .expectError(UnsupportedImageFormatException.class)
                .verify();

        verifyNoInteractions(ocrProvider, persistenceService);
    }
}
