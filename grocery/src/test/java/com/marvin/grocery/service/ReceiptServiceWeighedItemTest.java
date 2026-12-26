package com.marvin.grocery.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.marvin.grocery.dto.AddReceiptItemRequest;
import com.marvin.grocery.dto.ReceiptItemDTO;
import com.marvin.grocery.entity.ReceiptEntity;
import com.marvin.grocery.entity.ReceiptItemEntity;
import com.marvin.grocery.mapper.ReceiptMapper;
import com.marvin.grocery.repository.ReceiptItemRepository;
import com.marvin.grocery.repository.ReceiptRepository;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
@DisplayName("ReceiptService weighed items")
class ReceiptServiceWeighedItemTest {

    @Mock
    private ReceiptRepository receiptRepository;

    @Mock
    private ReceiptItemRepository receiptItemRepository;

    @Mock
    private ReceiptMapper receiptMapper;

    @Mock
    private ArticleService articleService;

    @InjectMocks
    private ReceiptService receiptService;

    @Test
    @DisplayName("addItem should price a fractional quantity, rounded to cents")
    void addItem_FractionalQuantity_RoundsPriceToCents() {
        final UUID receiptId = UUID.randomUUID();
        when(receiptRepository.findById(receiptId)).thenReturn(Optional.of(new ReceiptEntity()));
        when(receiptItemRepository.save(any(ReceiptItemEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(receiptMapper.toReceiptItemDTO(any(ReceiptItemEntity.class)))
                .thenReturn(new ReceiptItemDTO(1L, "Bananen", BigDecimal.ONE, BigDecimal.ONE, BigDecimal.ONE));

        StepVerifier.create(receiptService.addItem(receiptId,
                        new AddReceiptItemRequest("Bananen", new BigDecimal("0.532"), new BigDecimal("1.99"))))
                .expectNextCount(1)
                .verifyComplete();

        final ArgumentCaptor<ReceiptItemEntity> captor = ArgumentCaptor.forClass(ReceiptItemEntity.class);
        verify(receiptItemRepository).save(captor.capture());
        assertEquals(new BigDecimal("0.532"), captor.getValue().getQuantity());
        assertEquals(new BigDecimal("1.06"), captor.getValue().getPrice());
    }
}
