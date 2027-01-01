package com.marvin.itnews.repository;

import com.marvin.itnews.entity.Article;
import java.time.LocalDateTime;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

@Repository
public interface ArticleRepository extends JpaRepository<Article, Long> {

    boolean existsByLink(String link);

    Page<Article> findByCategory(String category, Pageable pageable);

    Page<Article> findBySource(String source, Pageable pageable);

    Page<Article> findByCategoryAndSource(
            String category, String source, Pageable pageable
    );

    Page<Article> findByIsRead(boolean isRead, Pageable pageable);

    Page<Article> findByCategoryAndIsRead(String category, boolean isRead, Pageable pageable);

    Page<Article> findBySourceAndIsRead(String source, boolean isRead, Pageable pageable);

    Page<Article> findByCategoryAndSourceAndIsRead(
            String category, String source, boolean isRead, Pageable pageable
    );

    /**
     * Deletes all articles that are older than the retention of their source. The retention is the largest value of the
     * feed configs named like the source; without such a feed config the default applies.
     *
     * @param now         the reference time
     * @param defaultDays retention in days for sources without a feed config
     * @return number of deleted articles
     */
    @Modifying
    @Query(value = """
            DELETE FROM it_news.article a
            WHERE a.published_at < CAST(:now AS TIMESTAMP) - INTERVAL '1 day' * COALESCE(
                (SELECT MAX(f.retention_days) FROM it_news.feed_config f WHERE f.name = a.source),
                :defaultDays)
            """, nativeQuery = true)
    int deleteExpiredArticles(LocalDateTime now, int defaultDays);

}
