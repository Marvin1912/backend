package com.marvin;

import static org.assertj.core.api.Assertions.assertThat;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/** Die Migration fuer die aktuellen Einstellungen (#312) laeuft auf gefuellten Tabellen in einer eigenen Datenbank. */
class MentalArithmeticSettingsMigrationIT extends AbstractIntegrationTest {

    private static final String DATABASE = "arithmetic_migration_it";

    private JdbcTemplate migrationDb;
    private DriverManagerDataSource dataSource;

    @BeforeEach
    void createDatabase() {
        jdbcTemplate.execute("DROP DATABASE IF EXISTS " + DATABASE + " WITH (FORCE)");
        jdbcTemplate.execute("CREATE DATABASE " + DATABASE);
        dataSource = new DriverManagerDataSource("jdbc:postgresql://localhost:15435/" + DATABASE, "marvin", "password");
        migrationDb = new JdbcTemplate(dataSource);
    }

    @AfterEach
    void dropDatabase() {
        jdbcTemplate.execute("DROP DATABASE IF EXISTS " + DATABASE + " WITH (FORCE)");
    }

    @Test
    void marksACopyOfTheLastWrittenSettingsAsCurrentWithoutTouchingTrainings() {
        migrate("1");
        insertSettings(1, "training");
        insertSettings(2, "standalone");
        migrationDb.update("INSERT INTO mental_arithmetic.arithmetic_session VALUES "
                + "('s1', now(), NULL, NULL, 'CREATED', 1, 0, 0, 0, 0, 0, 0, 1, 0, 0, FALSE, FALSE, NULL)");
        migrationDb.update("UPDATE mental_arithmetic.arithmetic_settings SET session_name = 'saved-last' WHERE id = 1");

        migrate("latest");

        assertThat(migrationDb.queryForObject("SELECT count(*) FROM mental_arithmetic.arithmetic_settings", Integer.class)).isEqualTo(3);
        assertThat(migrationDb.queryForObject(
                "SELECT session_name FROM mental_arithmetic.arithmetic_settings WHERE is_current", String.class)).isEqualTo("saved-last");
        assertThat(migrationDb.queryForObject("SELECT count(*) FROM mental_arithmetic.settings_operations o "
                + "JOIN mental_arithmetic.arithmetic_settings s ON s.id = o.settings_id WHERE s.is_current", Integer.class)).isEqualTo(2);
        assertThat(migrationDb.queryForObject("SELECT s.is_current FROM mental_arithmetic.arithmetic_session a "
                + "JOIN mental_arithmetic.arithmetic_settings s ON s.id = a.settings_id", Boolean.class)).isFalse();
    }

    @Test
    void leavesAnEmptyInstallationWithoutSettings() {
        migrate("1");

        migrate("latest");

        assertThat(migrationDb.queryForObject("SELECT count(*) FROM mental_arithmetic.arithmetic_settings", Integer.class)).isZero();
    }

    private void migrate(final String target) {
        Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration/mental-arithmetic")
                .schemas("mental_arithmetic")
                .table("flyway_schema_history_mental_arithmetic")
                .target(target)
                .load()
                .migrate();
    }

    private void insertSettings(final int id, final String name) {
        migrationDb.update("INSERT INTO mental_arithmetic.arithmetic_settings VALUES "
                + "(?, 'EASY', 10, NULL, TRUE, TRUE, TRUE, TRUE, FALSE, FALSE, ?, FALSE, FALSE, 3, TRUE, NULL, NULL)", id, name);
        migrationDb.update("INSERT INTO mental_arithmetic.settings_operations VALUES (?, 'ADDITION'), (?, 'SUBTRACTION')", id, id);
        migrationDb.queryForObject("SELECT setval('mental_arithmetic.arithmetic_settings_id_seq', ?)", Long.class, id);
    }
}
