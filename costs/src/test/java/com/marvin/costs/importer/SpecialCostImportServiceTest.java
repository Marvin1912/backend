package com.marvin.costs.importer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.marvin.common.costs.SpecialCostDTO;
import com.marvin.common.costs.SpecialCostEntryDTO;
import com.marvin.costs.entity.SpecialCostEntity;
import com.marvin.costs.entity.SpecialCostEntryEntity;
import com.marvin.costs.repository.SpecialCostEntryRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SpecialCostImportServiceTest {

    private static final LocalDate MONTH = LocalDate.of(2026, 3, 1);

    @Mock
    private SpecialCostEntryRepository repository;
    @Captor
    private ArgumentCaptor<SpecialCostEntryEntity> saved;

    @Test
    void addsNewEntriesAlthoughTheImportHasFewerThanStored() {
        stored(entity("a", "60.00"), entity("b", "70.00"), entity("c", "80.00"));

        importEntries(entry("d", "90.00"), entry("e", "90.00"));

        assertThat(savedDescriptions()).containsExactly("d", "e");
    }

    @Test
    void sameDescriptionWithAnotherAmountIsAnotherEntry() {
        stored(entity("a", "60.00"));

        importEntries(entry("a", "60.00000"), entry("a", "65.00"));

        assertThat(savedValues()).containsExactly(new BigDecimal("65.00"));
    }

    @Test
    void addsOnlyTheDifferenceOfEqualEntries() {
        stored(entity("a", "60.00"));

        importEntries(entry("a", "60.00"), entry("a", "60.00"));

        assertThat(savedDescriptions()).containsExactly("a");
    }

    @Test
    void addsNothingWhenImportedAgain() {
        stored(entity("a", "60.00"), entity("b", "70.00"));

        importEntries(entry("b", "70.00"), entry("a", "60.00"));

        verify(repository, never()).save(saved.capture());
    }

    private void stored(SpecialCostEntryEntity... entities) {
        when(repository.findBySpecialCostCostDate(MONTH)).thenReturn(Arrays.asList(entities));
    }

    private void importEntries(SpecialCostEntryDTO... entries) {
        new SpecialCostImportService(50, Set::of, repository, null)
                .importData(null, new SpecialCostDTO(MONTH, new ArrayList<>(List.of(entries))));
    }

    private List<String> savedDescriptions() {
        verify(repository, atLeast(1)).save(saved.capture());
        return saved.getAllValues().stream().map(SpecialCostEntryEntity::getDescription).toList();
    }

    private List<BigDecimal> savedValues() {
        verify(repository, atLeast(1)).save(saved.capture());
        return saved.getAllValues().stream().map(SpecialCostEntryEntity::getValue).toList();
    }

    private static SpecialCostEntryDTO entry(String description, String value) {
        return new SpecialCostEntryDTO(description, new BigDecimal(value), null);
    }

    private static SpecialCostEntryEntity entity(String description, String value) {
        final SpecialCostEntryEntity entity = new SpecialCostEntryEntity();
        entity.setDescription(description);
        entity.setValue(new BigDecimal(value));
        entity.setSpecialCost(new SpecialCostEntity());
        return entity;
    }
}
