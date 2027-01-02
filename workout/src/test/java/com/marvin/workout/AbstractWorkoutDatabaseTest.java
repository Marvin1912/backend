package com.marvin.workout;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.testcontainers.containers.PostgreSQLContainer;

/** Base class for tests running the module against a real PostgreSQL shared by all test classes. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public abstract class AbstractWorkoutDatabaseTest {

    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:15");

    private static final int MAX_RESPONSE_SIZE = 10 * 1024 * 1024;

    static {
        POSTGRES.start();
    }

    @Autowired
    protected JdbcClient jdbc;

    protected WebTestClient client;

    @Autowired
    void setClient(final WebTestClient webTestClient) {
        client = webTestClient.mutate()
                .codecs(codecs -> codecs.defaultCodecs().maxInMemorySize(MAX_RESPONSE_SIZE))
                .build();
    }

    @BeforeEach
    void truncateTables() {
        final List<String> tables = jdbc.sql("SELECT 'workout.' || tablename FROM pg_tables "
                        + "WHERE schemaname = 'workout' AND tablename <> 'flyway_schema_history_workout'")
                .query(String.class)
                .list();
        jdbc.sql("TRUNCATE TABLE " + String.join(", ", tables)).update();
    }
}
