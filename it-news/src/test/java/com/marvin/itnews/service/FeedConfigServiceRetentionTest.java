package com.marvin.itnews.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.marvin.itnews.dto.FeedSourceDTO;
import com.marvin.itnews.entity.FeedConfig;
import com.marvin.itnews.mapper.ItNewsMapper;
import com.marvin.itnews.repository.FeedConfigRepository;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Unit tests for the retention handling of {@link FeedConfigService}.
 */
@ExtendWith(MockitoExtension.class)
class FeedConfigServiceRetentionTest {

    private static final String URL = "https://example.com/rss";

    @Mock
    private FeedConfigRepository feedConfigRepository;

    private FeedConfigService service;

    @BeforeEach
    void setUp() {
        service = new FeedConfigService(feedConfigRepository, Mappers.getMapper(ItNewsMapper.class));
        when(feedConfigRepository.save(any(FeedConfig.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void createWithoutRetentionUsesSevenDays() {
        final FeedSourceDTO created = service.createFeedConfig(dto(null));

        assertThat(created.retentionDays()).isEqualTo(7);
    }

    @Test
    void createWithRetentionUsesGivenValue() {
        final FeedSourceDTO created = service.createFeedConfig(dto(30));

        assertThat(created.retentionDays()).isEqualTo(30);
    }

    @Test
    void updateWithoutRetentionKeepsExistingValue() {
        stubExisting(30);

        final FeedSourceDTO updated = service.updateFeedConfig(1, dto(null));

        assertThat(updated.retentionDays()).isEqualTo(30);
    }

    @Test
    void updateWithRetentionReplacesValue() {
        stubExisting(30);

        final FeedSourceDTO updated = service.updateFeedConfig(1, dto(14));

        assertThat(updated.retentionDays()).isEqualTo(14);
    }

    private void stubExisting(int retentionDays) {
        final FeedConfig existing = new FeedConfig();
        existing.setRetentionDays(retentionDays);
        when(feedConfigRepository.findById(1)).thenReturn(Optional.of(existing));
    }

    private FeedSourceDTO dto(Integer retentionDays) {
        return new FeedSourceDTO(null, "Feed", URL, "Java", true, retentionDays);
    }
}
