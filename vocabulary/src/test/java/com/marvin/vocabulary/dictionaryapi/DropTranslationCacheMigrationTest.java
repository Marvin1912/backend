package com.marvin.vocabulary.dictionaryapi;

import static org.assertj.core.api.Assertions.assertThat;

import com.marvin.vocabulary.suggestion.DictionaryTestDatabase;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.EncodedResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
class DropTranslationCacheMigrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:15");

    private static boolean cacheTableExists(final DataSource dataSource) throws SQLException {
        try (Connection connection = dataSource.getConnection();
                Statement statement = connection.createStatement();
                ResultSet rs = statement.executeQuery("SELECT to_regclass('vocabulary.translation_cache') IS NOT NULL")) {
            rs.next();
            return rs.getBoolean(1);
        }
    }

    @Test
    void migrationShouldDropTranslationCacheAndBeRepeatable() throws SQLException {
        final DataSource dataSource = DictionaryTestDatabase.migrate(POSTGRES);
        assertThat(cacheTableExists(dataSource)).isTrue();

        try (Connection connection = dataSource.getConnection()) {
            final EncodedResource script = new EncodedResource(new ClassPathResource("db/migration/vocabulary/V1_8__drop_translation_cache.sql"));
            ScriptUtils.executeSqlScript(connection, script);
            ScriptUtils.executeSqlScript(connection, script);
        }

        assertThat(cacheTableExists(dataSource)).isFalse();
    }
}
