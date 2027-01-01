package com.marvin;

import static org.assertj.core.api.Assertions.assertThat;

import com.marvin.itnews.configuration.ItNewsSchedulerConfig;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Die Bereinigung loescht Artikel nach der Aufbewahrungsdauer ihres Feeds (it-news). */
class ItNewsRetentionCleanupIT extends AbstractIntegrationTest {

    private static final String PREFIX = "retention-it-";

    @Autowired
    private ItNewsSchedulerConfig schedulerConfig;

    @BeforeEach
    void prepare() {
        truncateDataTables();
    }

    @AfterEach
    void removeTestData() {
        jdbcTemplate.update("DELETE FROM it_news.feed_config WHERE name LIKE '" + PREFIX + "%'");
        truncateDataTables();
    }

    @Test
    void feedWithoutExplicitValueKeepsSevenDays() {
        jdbcTemplate.update("INSERT INTO it_news.feed_config (name, url, category, active) VALUES (?, ?, 'IT', FALSE)",
                PREFIX + "default", "http://localhost:18089/" + PREFIX + "default");
        insertArticle("default", "young", 6);
        insertArticle("default", "old", 8);

        schedulerConfig.cleanUpOldArticles();

        assertThat(remainingTitles()).containsExactly("young");
    }

    @Test
    void feedWithThirtyDaysKeepsOlderArticles() {
        insertFeed("long", "a", 30);
        insertArticle("long", "young", 20);
        insertArticle("long", "old", 31);

        schedulerConfig.cleanUpOldArticles();

        assertThat(remainingTitles()).containsExactly("young");
    }

    @Test
    void articleOfUnknownSourceIsKeptSevenDays() {
        insertArticle("unknown", "young", 6);
        insertArticle("unknown", "old", 8);

        schedulerConfig.cleanUpOldArticles();

        assertThat(remainingTitles()).containsExactly("young");
    }

    @Test
    void largestValueWinsForFeedsWithTheSameName() {
        insertFeed("twin", "a", 10);
        insertFeed("twin", "b", 40);
        insertArticle("twin", "young", 35);
        insertArticle("twin", "old", 41);

        schedulerConfig.cleanUpOldArticles();

        assertThat(remainingTitles()).containsExactly("young");
    }

    private void insertFeed(final String name, final String urlSuffix, final int retentionDays) {
        jdbcTemplate.update("INSERT INTO it_news.feed_config (name, url, category, active, retention_days) "
                        + "VALUES (?, ?, 'IT', FALSE, ?)",
                PREFIX + name, "http://localhost:18089/" + PREFIX + name + "-" + urlSuffix, retentionDays);
    }

    private void insertArticle(final String source, final String title, final int ageInDays) {
        jdbcTemplate.update("INSERT INTO it_news.article (title, link, source, category, published_at) "
                        + "VALUES (?, ?, ?, 'IT', LOCALTIMESTAMP - ? * INTERVAL '1 day')",
                title, "http://localhost:18089/" + PREFIX + source + "/" + title, PREFIX + source, ageInDays);
    }

    private List<String> remainingTitles() {
        return jdbcTemplate.queryForList("SELECT title FROM it_news.article", String.class);
    }
}
