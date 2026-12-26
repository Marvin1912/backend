package com.marvin.vocabulary.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.marvin.vocabulary.dto.Flashcard;
import com.marvin.vocabulary.model.DeckEntity;
import com.marvin.vocabulary.model.FlashcardEntity;
import com.marvin.vocabulary.repository.DeckRepository;
import com.marvin.vocabulary.repository.FlashcardRepository;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class FlashcardServiceSyncFlagTest {

    @Mock
    private FlashcardRepository flashcardRepository;

    @Mock
    private DeckRepository deckRepository;

    @InjectMocks
    private FlashcardService flashcardService;

    private FlashcardEntity card;
    private FlashcardEntity counterpart;

    @BeforeEach
    void setUp() {
        final DeckEntity deck = new DeckEntity(1, "deck", null);
        final DeckEntity reverseDeck = new DeckEntity(2, "deck_reversed", deck);
        deck.setReverseDeck(reverseDeck);
        card = new FlashcardEntity(10, deck, null, null, "front", "back", null, true);
        counterpart = new FlashcardEntity(11, reverseDeck, card, null, "back", "front", null, true);
        card.setReverseFlashcard(counterpart);

        when(deckRepository.findById(1)).thenReturn(Optional.of(deck));
        when(flashcardRepository.findById(10)).thenReturn(Optional.of(card));
        when(flashcardRepository.save(any(FlashcardEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void syncReportClearsOnlyTheReportedCardAndAssignsTheAnkiIdOnlyToIt() {
        flashcardService.update(new Flashcard(10, 1, "deck", "guid-1", "front", "back", "", false));

        assertThat(card.isUpdated()).isFalse();
        assertThat(card.getAnkiId()).isEqualTo("guid-1");
        assertThat(counterpart.isUpdated()).isTrue();
        assertThat(counterpart.getAnkiId()).isNull();
    }

    @Test
    void syncReportLeavesAnAlreadySyncedCounterpartSynced() {
        counterpart.setUpdated(false);

        flashcardService.update(new Flashcard(10, 1, "deck", "guid-1", "front", "back", "", false));

        assertThat(counterpart.isUpdated()).isFalse();
    }

    @Test
    void userEditMarksBothCards() {
        card.setUpdated(false);
        counterpart.setUpdated(false);

        flashcardService.update(new Flashcard(10, 1, "deck", null, "new front", "back", null, true));

        assertThat(card.isUpdated()).isTrue();
        assertThat(counterpart.isUpdated()).isTrue();
    }

    @Test
    void changedContentMarksTheCounterpartEvenWithoutTheFlag() {
        counterpart.setUpdated(false);

        flashcardService.update(new Flashcard(10, 1, "deck", null, "new front", "back", null, false));

        assertThat(counterpart.isUpdated()).isTrue();
        assertThat(counterpart.getBack()).isEqualTo("new front");
    }
}
