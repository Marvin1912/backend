package com.marvin.workout.configuration;

import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Flyway configuration for the workout module. */
@Configuration("FlywayConfigWorkout")
public class FlywayConfig {

    /**
     * Configures and runs Flyway migrations for the workout schema.
     *
     * @param dataSource the datasource to use for migrations
     * @return the configured Flyway instance
     */
    @Bean(initMethod = "migrate")
    public Flyway flywayWorkout(DataSource dataSource) {
        return Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration/workout")
                .schemas("workout")
                .table("flyway_schema_history_workout")
                .baselineOnMigrate(true)
                .load();
    }
}
