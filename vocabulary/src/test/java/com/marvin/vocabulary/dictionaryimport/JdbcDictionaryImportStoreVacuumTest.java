package com.marvin.vocabulary.dictionaryimport;

import static org.assertj.core.api.Assertions.assertThat;

import com.marvin.vocabulary.suggestion.DictionaryTestDatabase;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
class JdbcDictionaryImportStoreVacuumTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:15");

    @Test
    void vacuumShouldMarkWordPagesAsAllVisibleForIndexOnlyScans() throws SQLException {
        final DataSource dataSource = DictionaryTestDatabase.migrate(POSTGRES);
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("INSERT INTO dictionary.word (id, word, suggestable) VALUES (1, 'house', true)");
            assertThat(allVisiblePages(statement)).isZero();

            new JdbcDictionaryImportStore(dataSource).vacuum();

            assertThat(allVisiblePages(statement)).isPositive();
        }
    }

    private static int allVisiblePages(final Statement statement) throws SQLException {
        try (ResultSet rs = statement.executeQuery("SELECT relallvisible FROM pg_class WHERE oid = 'dictionary.word'::regclass")) {
            rs.next();
            return rs.getInt(1);
        }
    }
}
