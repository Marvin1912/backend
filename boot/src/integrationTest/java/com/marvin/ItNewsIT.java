package com.marvin;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Loest den RSS-Abruf aus; die Feeds liefert WireMock, anschliessend muessen die Artikel in der Datenbank stehen (it-news). */
class ItNewsIT extends AbstractIntegrationTest {

    private static final int FEED_COUNT = 7;
    private static final int ARTICLES_PER_FEED = 2;

    @BeforeEach
    void prepare() {
        truncateDataTables();
        resetWireMockJournal();
    }

    @Test
    void fetchStoresArticlesFromWireMockFeeds() {
        webTestClient.post().uri("/it-news/fetch").exchange().expectStatus().isOk();

        assertThat(wireMockRequests("/rss/")).hasSize(FEED_COUNT);
        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM it_news.article", Integer.class))
                .isEqualTo(FEED_COUNT * ARTICLES_PER_FEED);
        assertThat(jdbcTemplate.queryForList("SELECT DISTINCT link FROM it_news.article", String.class))
                .allSatisfy(link -> assertThat(link).startsWith("http://localhost:18089/articles/rss/"));

        webTestClient.get().uri("/it-news/articles?size=50").exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.totalElements").isEqualTo(FEED_COUNT * ARTICLES_PER_FEED);
    }
}
