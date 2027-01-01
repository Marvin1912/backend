package com.marvin.itnews.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.marvin.itnews.entity.FeedConfig;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

/**
 * Unit tests for the retention mapping of {@link ItNewsMapper}.
 */
class ItNewsMapperRetentionTest {

    @Test
    void mapsRetentionDays() {
        final FeedConfig feedConfig = new FeedConfig();
        feedConfig.setRetentionDays(30);

        assertThat(Mappers.getMapper(ItNewsMapper.class).toFeedSourceDTO(feedConfig).retentionDays()).isEqualTo(30);
    }
}
