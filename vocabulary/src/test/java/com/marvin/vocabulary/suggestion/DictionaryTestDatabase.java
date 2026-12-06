package com.marvin.vocabulary.suggestion;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import javax.sql.DataSource;
import org.postgresql.ds.PGSimpleDataSource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.core.io.support.EncodedResource;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Creates the dictionary schema in a PostgreSQL test container from the real Flyway migration scripts.
 */
public final class DictionaryTestDatabase {

    private static final String MIGRATION_DIR = "db/migration/vocabulary/";

    private DictionaryTestDatabase() {
    }

    /**
     * Applies the dictionary migrations to the given container.
     *
     * @param postgres the running container
     * @return a data source for it
     * @throws SQLException if a script fails
     */
    public static DataSource migrate(final PostgreSQLContainer<?> postgres) throws SQLException {
        final PGSimpleDataSource dataSource = new PGSimpleDataSource();
        dataSource.setUrl(postgres.getJdbcUrl());
        dataSource.setUser(postgres.getUsername());
        dataSource.setPassword(postgres.getPassword());
        try (Connection connection = dataSource.getConnection()) {
            try (Statement statement = connection.createStatement()) {
                statement.execute("CREATE SCHEMA IF NOT EXISTS vocabulary");
            }
            for (final String script : new String[] {"V1_6__dictionary_schema.sql", "V1_7__dictionary_suggestion_index.sql"}) {
                ScriptUtils.executeSqlScript(connection, new EncodedResource(new ClassPathResource(MIGRATION_DIR + script)));
            }
        }
        return dataSource;
    }
}
