package com.marvin;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.web.reactive.DispatcherHandler;

/** Prueft, dass die gesamte Anwendung startet und das Schema ausschliesslich durch die Flyway-Container angelegt wurde. */
class ApplicationContextIT extends AbstractIntegrationTest {

    private static final List<String> HISTORY_TABLES = List.of(
            "plants.flyway_schema_history_plants",
            "it_news.flyway_schema_history_it_news",
            "vocabulary.flyway_schema_history_vocabulary",
            "finance.flyway_schema_history",
            "exports.flyway_schema_history",
            "images.flyway_schema_history_images",
            "mental_arithmetic.flyway_schema_history_mental_arithmetic",
            "grocery.flyway_schema_history_grocery",
            "nutrition.flyway_schema_history_nutrition",
            "workout.flyway_schema_history_workout");

    @Autowired
    private ApplicationContext context;

    @Test
    void contextLoads() {
        assertThat(context.getBeanNamesForType(DispatcherHandler.class)).isNotEmpty();
    }

    @Test
    void allFlywayHistoryTablesReportOnlySuccessfulMigrations() {
        for (final String table : HISTORY_TABLES) {
            final Integer failed = jdbcTemplate.queryForObject("SELECT count(*) FROM " + table + " WHERE success = false", Integer.class);
            final Integer total = jdbcTemplate.queryForObject("SELECT count(*) FROM " + table, Integer.class);
            assertThat(failed).as("failed migrations in %s", table).isZero();
            assertThat(total).as("applied migrations in %s", table).isPositive();
        }
    }

    @Test
    void applicationFlywayBeansFoundNothingLeftToMigrate() {
        // Die Flyway-Container haben bereits alles migriert; ein erneutes migrate() der App-Beans muss ein No-Op sein.
        final var flywayBeans = context.getBeansOfType(Flyway.class);
        assertThat(flywayBeans).hasSize(HISTORY_TABLES.size());
        flywayBeans.forEach((name, flyway) -> assertThat(flyway.info().pending()).as("pending migrations of %s", name).isEmpty());
    }
}
