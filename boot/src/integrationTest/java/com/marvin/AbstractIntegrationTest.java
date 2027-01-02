package com.marvin;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * Basis fuer alle Integrationstests: startet die komplette Anwendung gegen die lokale docker-compose-it.yaml-Umgebung
 * (PostgreSQL, InfluxDB, WireMock). Alle Tests teilen sich einen Spring-Kontext.
 */
@SpringBootTest(classes = Application.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("it")
public abstract class AbstractIntegrationTest {

    /** Basis-URL des WireMock-Containers (Host-Port aus docker-compose-it.yaml). */
    protected static final String WIREMOCK_URL = "http://localhost:18089";
    /** Basis-URL der InfluxDB (Host-Port aus docker-compose-it.yaml). */
    protected static final String INFLUX_URL = "http://localhost:18086";
    /** Admin-Token der InfluxDB aus docker-compose-it.yaml. */
    protected static final String INFLUX_TOKEN = "it-influx-admin-token";

    private static final Path TEMP_DIR = createTempDir();
    private static final Duration TIMEOUT = Duration.ofSeconds(60);
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String SCHEMAS = "'plants','it_news','vocabulary','dictionary','finance','exports','images',"
            + "'mental_arithmetic','grocery','nutrition','workout'";
    /** Per Migration befuellte Referenzdaten, die beim Leeren der Tabellen erhalten bleiben. */
    private static final Set<String> REFERENCE_TABLES = Set.of(
            "it_news.feed_config", "it_news.feed_config_aud",
            "nutrition.meal_plan", "nutrition.meal_plan_section", "nutrition.meal_plan_source", "nutrition.meal_plan_row");

    @Autowired
    protected JdbcTemplate jdbcTemplate;

    /** Client gegen den gestarteten Anwendungsserver. */
    protected WebTestClient webTestClient;

    @LocalServerPort
    private int port;

    private final WebClient wireMockAdmin = WebClient.builder().baseUrl(WIREMOCK_URL + "/__admin").build();

    @DynamicPropertySource
    static void fileSystemProperties(final DynamicPropertyRegistry registry) {
        registry.add("camt.import.file.in", () -> dir("camt-in"));
        registry.add("camt.import.file.done", () -> dir("camt-done"));
        registry.add("importer.in.costs", () -> dir("importer-in"));
        registry.add("importer.done", () -> dir("importer-done"));
        registry.add("uploader.cost-export-folder", () -> dir("export"));
        registry.add("backup.upload.watch-dir", () -> dir("backup-in"));
        registry.add("backup.upload.done-dir", () -> dir("backup-done"));
        registry.add("backup.upload.error-dir", () -> dir("backup-error"));
        registry.add("vocabulary.dictionary.import.file", () -> TEMP_DIR.resolve("dictionary.jsonl.gz").toString());
    }

    @BeforeEach
    void bindClient() {
        webTestClient = WebTestClient.bindToServer()
                .baseUrl("http://localhost:" + port)
                .responseTimeout(TIMEOUT)
                .codecs(configurer -> configurer.defaultCodecs().maxInMemorySize(16 * 1024 * 1024))
                .build();
    }

    @AfterEach
    void assertNoUnmatchedWireMockRequests() {
        assertThat(wireMockUnmatchedRequests())
                .as("requests without a matching WireMock stub (answered with 599)")
                .isEmpty();
    }

    /** Leert das Request-Journal von WireMock. */
    protected void resetWireMockJournal() {
        wireMockAdmin.delete().uri("/requests").retrieve().toBodilessEntity().block(TIMEOUT);
    }

    /**
     * Liefert alle im Journal aufgezeichneten Requests, deren URL den Pfad enthaelt.
     *
     * @param urlPart Teil der URL
     * @return die aufgezeichneten Requests im WireMock-JSON-Format
     */
    protected List<JsonNode> wireMockRequests(final String urlPart) {
        final JsonNode body = wireMockAdmin.get().uri("/requests").retrieve().bodyToMono(JsonNode.class).block(TIMEOUT);
        final List<JsonNode> result = new ArrayList<>();
        for (final JsonNode request : body.get("requests")) {
            if (request.get("request").get("url").asText().contains(urlPart)) {
                result.add(request.get("request"));
            }
        }
        return result;
    }

    /**
     * Liefert alle Requests, die auf keinen Stub gepasst haben.
     *
     * @return die nicht gematchten Requests im WireMock-JSON-Format
     */
    protected List<JsonNode> wireMockUnmatchedRequests() {
        final JsonNode body = wireMockAdmin.get().uri("/requests/unmatched").retrieve().bodyToMono(JsonNode.class).block(TIMEOUT);
        final List<JsonNode> result = new ArrayList<>();
        body.get("requests").forEach(result::add);
        return result;
    }

    /** Leert alle Datentabellen, ausser Flyway-History-Tabellen, Envers-revinfo und per Migration befuellten Referenzdaten. */
    protected void truncateDataTables() {
        final List<String> tables = jdbcTemplate.queryForList(
                "SELECT table_schema || '.' || table_name FROM information_schema.tables "
                        + "WHERE table_type = 'BASE TABLE' AND table_schema IN (" + SCHEMAS + ") "
                        + "AND table_name NOT LIKE 'flyway_schema_history%'", String.class);
        final List<String> toTruncate = tables.stream().filter(table -> !REFERENCE_TABLES.contains(table)).toList();
        if (!toTruncate.isEmpty()) {
            jdbcTemplate.execute("TRUNCATE TABLE " + String.join(", ", toTruncate) + " RESTART IDENTITY CASCADE");
        }
    }

    /**
     * Parst JSON in einen Baum.
     *
     * @param json der JSON-Text
     * @return der geparste Baum
     */
    protected static JsonNode parseJson(final String json) {
        try {
            return MAPPER.readTree(json);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String dir(final String name) {
        try {
            return Files.createDirectories(TEMP_DIR.resolve(name)).toString();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Path createTempDir() {
        try {
            return Files.createTempDirectory("backend-it-");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
