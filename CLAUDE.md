# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Build & Test Commands

```bash
# Build the entire project
./gradlew build

# Build a specific module
./gradlew :plants:build

# Run all tests
./gradlew test

# Run tests for a specific module
./gradlew :plants:test

# Run a single test class
./gradlew :plants:test --tests PlantControllerTest

# Run a single test method
./gradlew :plants:test --tests PlantControllerTest.testMethod

# Checkstyle (enforced, zero warnings allowed)
./gradlew checkstyleMain checkstyleTest
./gradlew checkstyleAll    # all subprojects at once

# Build the Spring Boot JAR (boot module only)
./gradlew :boot:bootJar

# Build Docker image
./gradlew buildAdapterDockerImage

# Local PostgreSQL (costs-db on port 5432, user=marvin, password=password, db=costs)
docker compose -f docker-compose-local.yaml up -d
```

## Architecture

This is a **multi-module Gradle monolith** using Spring Boot with an orthogonal architecture. All modules are packaged into a single Spring Boot JAR (`backend.jar`) via the `boot` module. Every module except `common` automatically depends on `common` (configured in root `build.gradle`).

### Core Modules

- **boot** - Application entry point (`com.marvin.Application`). Aggregates all 17 modules, enables scheduling. Only module that produces a bootJar.
- **common** - Shared utilities (JacksonMapper, DTOs, NullSafeUtil). No dependencies of its own.
- **api** - REST API facade and orchestration layer. Depends on costs, backup, uploader, camt.

### Domain Modules

- **costs** - Financial cost management (daily/special costs, accounting imports). Owns Flyway migrations, depends on influxdb, camt.
- **backup** - Owns backup operations tracking and run history (exposed via `BackupRunController` in `api`). Uses Hibernate Envers for audit trail. Depends on uploader.
- **camt** - CAMT (ISO 20022) XML bank message parsing. Uses xjc plugin for schema-to-Java generation.

### Infrastructure Modules

- **influxdb** - InfluxDB time-series client wrapper for metrics storage.
- **uploader** - Google Drive file upload/download and ZIP compression.

### Feature Modules

Self-contained vertical slices, each with own Flyway migrations in separate schemas:

- **plants** - Plant/gardening tracking with images and cost associations. Includes Prometheus metrics.
- **it-news** - IT news RSS feed aggregator with feed config management.
- **vocabulary** - Language learning with Anki sync integration. Uses OpenAPI generator.
- **mental-arithmetic** - Arithmetic exercises with difficulty levels and performance tracking.
- **image-server** - Image upload/storage and retrieval service.
- **climate** - Temperature/climate readings. Depends on influxdb.
- **grocery** - Receipt/grocery tracking with Tesseract OCR (`tess4j`) and receipt parsing. Depends on costs; owns Flyway migrations.
- **workout** - Server side of the offline gym tracker: idempotent sync of exercises, training plans and workouts plus exercise images. Owns Flyway migrations.

### Legacy (not in settings.gradle)

The `importer/` directory exists but is not included as a Gradle module. It is orphaned and not wired into the boot application.

### Key Technical Choices

- **Reactive stack**: Spring WebFlux (not MVC) — controllers return `Mono<>` / `Flux<>`
- **Mapping**: MapStruct for entity-DTO conversion (`@Mapper(componentModel = "spring")`)
- **Metrics**: Micrometer/Prometheus gauges (e.g., plant watering/fertilizing status)
- **API docs**: Springdoc OpenAPI with WebFlux UI
- **`-parameters` compiler flag** is enabled (preserves parameter names at runtime)

## Testing

- JUnit 5 + Mockito + `reactor-test` (StepVerifier for reactive assertions)
- Tests use `@ExtendWith(MockitoExtension.class)` for unit tests

### Test-Driven Development (mandatory)

- **Write the test first.** For every piece of logic, write a failing test before writing the
  implementation. Follow the red → green → refactor cycle.
- **Tests are the contract — do not change them to make code pass.** Once a test is written, the
  implementation (logic) is what must change. The logic has the highest priority and must be
  adapted to satisfy the tests, never the other way around.
- **If a test genuinely needs to change, ask the user first** before modifying it.

## Integration Tests

Full-application tests (`@SpringBootTest`) in `boot/src/integrationTest` run against a local docker-compose stack with
**zero outbound network connections**: external HTTP is answered by a WireMock container, Google Drive by the in-memory
`StubDriveClient` (`uploader.drive.mode=stub`). They are **not** part of `test`/`check`/`build`.

```bash
# 1. Start the stack (own compose project name, never touches other containers)
docker compose -p backend-it -f docker-compose-it.yaml up -d --wait

# 2. Run the integration tests
./gradlew :boot:integrationTest

# 3. Stop the stack and delete its data
docker compose -p backend-it -f docker-compose-it.yaml down -v
```

- **Services / host ports** (all bound to 127.0.0.1): PostgreSQL `15435` (db `costs`, user `marvin`/`password`),
  InfluxDB `18086` (org `wildfly_domain`, token `it-influx-admin-token`, buckets `costs` and `sensor_data`),
  WireMock `18089` (admin API under `/__admin`).
- **Schema**: created by one-shot `flyway-*` containers (image pinned to the Flyway version managed by Spring Boot),
  one per module, mirroring the settings of the module's `*FlywayConfig` (schema, history table, baseline). If you add
  a module with its own Flyway config, add a matching `flyway-<module>` service to `docker-compose-it.yaml` and chain it
  into the `depends_on` order. The `seed` service (`integration/seed/*.sql`) rewrites `it_news.feed_config` URLs to WireMock.
- **Config**: `boot/src/integrationTest/resources/application-it.yaml` (profile `it`) points every external base URL to
  `http://localhost:18089`. File-system paths are set per run in `AbstractIntegrationTest`.
- **Adding a WireMock stub**: put a mapping JSON in `integration/wiremock/mappings/` (response bodies in
  `integration/wiremock/__files/`; response templating is enabled via `"transformers": ["response-template"]`, e.g. for
  dates relative to `now`) and restart WireMock (`docker compose -p backend-it -f docker-compose-it.yaml restart wiremock`).
  Requests without a stub get HTTP 599 from the low-priority catch-all mapping and fail the running test
  (`AbstractIntegrationTest` asserts that `/__admin/requests/unmatched` is empty after every test).
- **Writing tests**: name classes `*IT`, extend `AbstractIntegrationTest` (shared Spring context, `webTestClient`,
  `jdbcTemplate`, `resetWireMockJournal()`, `wireMockRequests(..)`, `truncateDataTables()`). `NoExternalUrlsIT` guards
  that no configured URL points to a non-localhost host.
- Checkstyle covers the source set: `./gradlew :boot:checkstyleIntegrationTest`.

## Agent Workflow

- **All development tasks** must use the `java-developer` agent.
- **When a GitHub issue has been finished**, a PR must be created and merged into `master`.
- **For every new feature**, use the `tdd-test-guardian` agent to verify that existing tests were
  not modified. If tests were changed, it must stop and ask the user before anything proceeds.
