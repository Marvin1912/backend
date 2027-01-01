package com.marvin.itnews.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.marvin.itnews.entity.Article;
import com.marvin.itnews.entity.FeedConfig;
import com.marvin.itnews.repository.ArticleRepository;
import com.marvin.itnews.repository.FeedConfigRepository;
import com.rometools.rome.feed.synd.SyndContent;
import com.rometools.rome.feed.synd.SyndContentImpl;
import com.rometools.rome.feed.synd.SyndEntry;
import com.rometools.rome.feed.synd.SyndEntryImpl;
import com.rometools.rome.feed.synd.SyndFeed;
import com.rometools.rome.feed.synd.SyndFeedImpl;
import com.rometools.rome.io.SyndFeedOutput;
import java.io.ByteArrayInputStream;
import java.net.http.HttpClient;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * Unit tests for date fallback, description fallback and per-feed retention of {@link RssFetcherService}.
 */
@ExtendWith(MockitoExtension.class)
class RssFetcherServiceRetentionTest {

    private static final String ARTICLE_LINK = "https://example.com/article";

    @Mock
    private ArticleRepository articleRepository;

    @Mock
    private FeedConfigRepository feedConfigRepository;

    @Mock
    private HttpClient httpClient;

    private RssFetcherService service;
    private FeedConfig feedConfig;

    @BeforeEach
    void setUp() {
        service = new RssFetcherService(articleRepository, feedConfigRepository, httpClient);

        feedConfig = new FeedConfig();
        feedConfig.setName("Test Feed");
        feedConfig.setCategory("tech");
        feedConfig.setUrl("https://example.com/rss");
        feedConfig.setActive(true);
    }

    @Test
    void shouldNotSaveUpdatedOnlyEntryOlderThanRetention() throws Exception {
        final SyndEntry entry = buildEntry();
        entry.setUpdatedDate(daysAgo(20));

        fetch("atom_1.0", entry);

        verify(articleRepository, never()).save(any());
    }

    @Test
    void shouldSaveRecentUpdatedOnlyEntryWithUpdatedDate() throws Exception {
        final Date updated = daysAgo(3);
        final SyndEntry entry = buildEntry();
        entry.setUpdatedDate(updated);

        fetch("atom_1.0", entry);

        assertThat(savedArticle().getPublishedAt())
                .isEqualTo(LocalDateTime.ofInstant(updated.toInstant(), ZoneId.systemDefault()));
    }

    @Test
    void shouldUseContentsWhenDescriptionIsMissing() throws Exception {
        final SyndEntry entry = buildEntry();
        entry.setPublishedDate(daysAgo(1));
        entry.setContents(List.of(content("<p>Full <b>content</b></p>")));

        fetch("atom_1.0", entry);

        assertThat(savedArticle().getDescription()).isEqualTo("Full content");
    }

    @Test
    void shouldUseContentsWhenDescriptionIsBlankAfterStripping() throws Exception {
        final SyndEntry entry = buildEntry();
        entry.setPublishedDate(daysAgo(1));
        entry.setDescription(content("<p> </p>"));
        entry.setContents(List.of(content("<p>Encoded content</p>")));

        fetch("rss_2.0", entry);

        assertThat(savedArticle().getDescription()).isEqualTo("Encoded content");
    }

    @Test
    void shouldTruncateContentsToMaximumLength() throws Exception {
        final SyndEntry entry = buildEntry();
        entry.setPublishedDate(daysAgo(1));
        entry.setContents(List.of(content("a".repeat(4100))));

        fetch("atom_1.0", entry);

        assertThat(savedArticle().getDescription()).hasSize(4000);
    }

    @Test
    void shouldStoreNullDescriptionWhenDescriptionAndContentsAreBlank() throws Exception {
        final SyndEntry entry = buildEntry();
        entry.setPublishedDate(daysAgo(1));
        entry.setDescription(content("<p></p>"));

        fetch("rss_2.0", entry);

        assertThat(savedArticle().getDescription()).isNull();
    }

    @Test
    void shouldKeepTwentyDayOldEntryOfFeedWithThirtyDaysRetention() throws Exception {
        feedConfig.setRetentionDays(30);
        final SyndEntry entry = buildEntry();
        entry.setPublishedDate(daysAgo(20));

        fetch("rss_2.0", entry);

        assertThat(savedArticle().getLink()).isEqualTo(ARTICLE_LINK);
    }

    @Test
    void shouldSkipTwentyDayOldEntryOfFeedWithSevenDaysRetention() throws Exception {
        feedConfig.setRetentionDays(7);
        final SyndEntry entry = buildEntry();
        entry.setPublishedDate(daysAgo(20));

        fetch("rss_2.0", entry);

        verify(articleRepository, never()).save(any());
    }

    private Article savedArticle() {
        final ArgumentCaptor<Article> captor = ArgumentCaptor.forClass(Article.class);
        verify(articleRepository).save(captor.capture());
        return captor.getValue();
    }

    @SuppressWarnings("unchecked")
    private void fetch(String feedType, SyndEntry entry) throws Exception {
        final SyndFeed feed = new SyndFeedImpl();
        feed.setFeedType(feedType);
        feed.setTitle("Test Feed");
        feed.setLink("https://example.com");
        feed.setDescription("Test");
        feed.setEntries(List.of(entry));
        final byte[] xml = new SyndFeedOutput().outputString(feed).getBytes(StandardCharsets.UTF_8);
        final HttpResponse<Object> response = mock(HttpResponse.class);
        when(response.body()).thenReturn(new ByteArrayInputStream(xml));
        when(httpClient.send(any(), any())).thenReturn(response);
        when(feedConfigRepository.findByActiveTrue()).thenReturn(List.of(feedConfig));
        when(articleRepository.existsByLink(ARTICLE_LINK)).thenReturn(false);

        service.fetchAllFeeds();
    }

    private SyndEntry buildEntry() {
        final SyndEntry entry = new SyndEntryImpl();
        entry.setTitle("Test Article");
        entry.setLink(ARTICLE_LINK);
        return entry;
    }

    private SyndContent content(String value) {
        final SyndContent content = new SyndContentImpl();
        content.setType("html");
        content.setValue(value);
        return content;
    }

    private Date daysAgo(int days) {
        return Date.from(LocalDateTime.now().minusDays(days).truncatedTo(ChronoUnit.SECONDS)
                .atZone(ZoneId.systemDefault()).toInstant());
    }
}
