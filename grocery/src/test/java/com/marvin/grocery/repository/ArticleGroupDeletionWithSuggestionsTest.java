package com.marvin.grocery.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.marvin.grocery.configuration.FlywayConfig;
import com.marvin.grocery.entity.ArticleEntity;
import com.marvin.grocery.entity.ArticleGroupEntity;
import com.marvin.grocery.entity.ArticleGroupSuggestionEntity;
import com.marvin.grocery.entity.SuggestionSource;
import com.marvin.grocery.entity.SuggestionStatus;
import com.marvin.grocery.service.ArticleGroupDeletionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Verifies that an article group can be deleted although matching suggestions reference it. */
@DataJpaTest
@Import({FlywayConfig.class, ArticleGroupDeletionService.class})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
class ArticleGroupDeletionWithSuggestionsTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:15");

    @Autowired
    private ArticleGroupDeletionService deletionService;

    @Autowired
    private ArticleRepository articleRepository;

    @Autowired
    private ArticleGroupRepository articleGroupRepository;

    @Autowired
    private ArticleGroupSuggestionRepository suggestionRepository;

    @ParameterizedTest
    @EnumSource(SuggestionStatus.class)
    void deletesGroupAndItsSuggestionsAndFreesTheArticle(final SuggestionStatus status) {
        final ArticleGroupEntity group = articleGroupRepository.save(newGroup("Dairy " + status));
        final ArticleEntity article = newArticle("Butter " + status);
        article.setArticleGroup(group);
        articleRepository.saveAndFlush(article);
        suggestionRepository.saveAndFlush(newSuggestion(article, group, status));

        deletionService.deleteAndDetach(group.getId());
        articleGroupRepository.flush();

        assertThat(articleGroupRepository.findById(group.getId())).isEmpty();
        assertThat(articleRepository.findById(article.getId()).orElseThrow().getArticleGroup()).isNull();
        assertThat(suggestionRepository.count()).isZero();
    }

    @Test
    void keepsSuggestionsOfOtherGroups() {
        final ArticleGroupEntity deleted = articleGroupRepository.save(newGroup("Deleted"));
        final ArticleGroupEntity kept = articleGroupRepository.save(newGroup("Kept"));
        final ArticleEntity article = articleRepository.saveAndFlush(newArticle("Quark"));
        suggestionRepository.saveAndFlush(newSuggestion(article, deleted, SuggestionStatus.REJECTED));
        suggestionRepository.saveAndFlush(newSuggestion(article, kept, SuggestionStatus.REJECTED));

        deletionService.deleteAndDetach(deleted.getId());
        articleGroupRepository.flush();

        assertThat(suggestionRepository.count()).isEqualTo(1);
    }

    private ArticleGroupSuggestionEntity newSuggestion(
            final ArticleEntity article, final ArticleGroupEntity group, final SuggestionStatus status) {
        final ArticleGroupSuggestionEntity suggestion = new ArticleGroupSuggestionEntity();
        suggestion.setArticle(article);
        suggestion.setSuggestedGroup(group);
        suggestion.setScore(0.8);
        suggestion.setSource(SuggestionSource.HEURISTIC);
        suggestion.setStatus(status);
        return suggestion;
    }

    private ArticleEntity newArticle(final String name) {
        final ArticleEntity article = new ArticleEntity();
        article.setName(name);
        article.setNormalizedName(name.toLowerCase());
        return article;
    }

    private ArticleGroupEntity newGroup(final String name) {
        final ArticleGroupEntity group = new ArticleGroupEntity();
        group.setName(name);
        return group;
    }
}
