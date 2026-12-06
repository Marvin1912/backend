package com.marvin.vocabulary.dictionaryapi;

import static org.assertj.core.api.Assertions.assertThat;

import com.marvin.vocabulary.suggestion.DictionaryTestDatabase;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
class DictionaryRepositoryTranslationsTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:15");

    private static DataSource dataSource;

    private DictionaryRepository repository;

    @BeforeAll
    static void migrate() throws SQLException {
        dataSource = DictionaryTestDatabase.migrate(POSTGRES);
    }

    @BeforeEach
    void setUp() throws SQLException {
        execute("TRUNCATE dictionary.word CASCADE",
                "INSERT INTO dictionary.word (id, word, article) VALUES (1, 'house', 'a'), (2, 'stupendous', NULL)",
                "INSERT INTO dictionary.word_entry (id, word_id, pos) VALUES (10, 1, 'noun'), (11, 1, 'verb'), (12, 2, 'adj')",
                "INSERT INTO dictionary.word_sense (id, entry_id, gloss) VALUES (100, 10, 'a building'), (101, 11, 'to shelter'), (102, 12, 'amazing')",
                "INSERT INTO dictionary.word_translation (id, entry_id, german_word, sense_hint, tags) VALUES "
                        + "(1002, 10, 'Gebaeude', NULL, NULL), (1001, 10, 'Haus', 'human abode', ARRAY['neuter']), "
                        + "(1003, 11, 'unterbringen', 'to shelter', ARRAY[]::text[])");
        repository = new DictionaryRepository(dataSource);
    }

    private static void execute(final String... statements) throws SQLException {
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            for (final String sql : statements) {
                statement.execute(sql);
            }
        }
    }

    @Test
    void findByTermShouldLoadTranslationsPerEntryInIdOrder() {
        final LookupWord house = repository.findByTerm("house").get(0);

        assertThat(house.entries().get(0).translations()).containsExactly(
                new LookupTranslation("Haus", "human abode", List.of("neuter")),
                new LookupTranslation("Gebaeude", null, List.of()));
        assertThat(house.entries().get(1).translations()).containsExactly(new LookupTranslation("unterbringen", "to shelter", List.of()));
    }

    @Test
    void findByTermShouldReturnEmptyTranslationsForEntryWithoutAny() {
        final LookupWord word = repository.findByTerm("stupendous").get(0);

        assertThat(word.entries().get(0).translations()).isEmpty();
        assertThat(word.entries().get(0).senses()).hasSize(1);
    }
}
