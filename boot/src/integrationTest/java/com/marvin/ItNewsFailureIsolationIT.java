package com.marvin;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Ein nicht speicherbarer Artikel (Titel zu lang) darf nur selbst uebersprungen werden (#322). */
class ItNewsFailureIsolationIT extends AbstractIntegrationTest {

    private static final int FEED_COUNT = 7;
    private static final int ARTICLES_PER_FEED = 2;

    @BeforeEach
    void prepare() {
        truncateDataTables();
        jdbcTemplate.update("UPDATE it_news.feed_config SET url = 'http://localhost:18089/rss-invalid/overlong.xml' "
                + "WHERE id = (SELECT min(id) FROM it_news.feed_config WHERE active)");
    }

    @AfterEach
    void restoreFeeds() {
        jdbcTemplate.update("UPDATE it_news.feed_config SET url = 'http://localhost:18089/rss/' || id || '.xml'");
    }

    @Test
    void onlyTheUnstorableArticleIsSkipped() {
        webTestClient.post().uri("/it-news/fetch").exchange().expectStatus().isOk();

        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM it_news.article", Integer.class))
                .isEqualTo(FEED_COUNT * ARTICLES_PER_FEED - 1);
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM it_news.article WHERE title = 'Gueltiger Artikel'", Integer.class))
                .isEqualTo(1);
    }
}
