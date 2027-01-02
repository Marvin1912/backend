package com.marvin.workout.controller;

import static org.assertj.core.api.Assertions.assertThat;

import com.marvin.workout.AbstractWorkoutDatabaseTest;
import com.marvin.workout.dto.SyncResponse;
import com.marvin.workout.dto.SyncResultDTO;
import com.marvin.workout.dto.SyncStatus;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;

/** Checks that timestamps outside the years 2000 to 2100 only reject the record they belong to. */
class SyncTimestampRangeTest extends AbstractWorkoutDatabaseTest {

    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID VALID_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final String VALID_TIME = "\"2027-01-02T10:00:00Z\"";

    @ParameterizedTest(name = "{0} {1} {2}")
    @MethodSource("outsideTheRange")
    void rejectsOnlyTheRecordOutsideTheRange(final String type, final String field, final String value) {
        final SyncResponse response = send(type, field, '"' + value + '"');

        assertThat(response.results()).containsExactly(
                new SyncResultDTO(ID, SyncStatus.REJECTED, "Ungültiger Zeitpunkt"),
                new SyncResultDTO(VALID_ID, SyncStatus.APPLIED, null));
        assertThat(storedIds(type)).containsExactly(VALID_ID);
    }

    @ParameterizedTest(name = "{0} {1} {2}")
    @MethodSource("atTheLimits")
    void acceptsTheLimits(final String type, final String field, final String value) {
        final SyncResponse response = send(type, field, '"' + value + '"');

        assertThat(response.results()).containsExactly(
                new SyncResultDTO(ID, SyncStatus.APPLIED, null),
                new SyncResultDTO(VALID_ID, SyncStatus.APPLIED, null));
        assertThat(storedIds(type)).containsExactlyInAnyOrder(ID, VALID_ID);
    }

    // JSON numbers are read as seconds since 1970; the last one is a date in milliseconds.
    @ParameterizedTest
    @ValueSource(strings = {"1e400", "-1e400", "99999999999999999999", "-99999999999999999999", "9223372036854775807", "1798884000000"})
    void extremeNumberRejectsOnlyItsRecord(final String value) {
        final SyncResponse response = send("exercise", "updatedAt", value);

        assertThat(response.results()).extracting(SyncResultDTO::id).containsExactly(ID, VALID_ID);
        assertThat(response.results()).extracting(SyncResultDTO::status).containsExactly(SyncStatus.REJECTED, SyncStatus.APPLIED);
        assertThat(storedIds("exercise")).containsExactly(VALID_ID);
    }

    static Stream<Arguments> outsideTheRange() {
        return forEachField("-1000000000-01-01T00:00:00Z", "-5000-01-01T00:00:00Z", "1999-12-31T23:59:59.999999Z",
                "2101-01-01T00:00:00Z", "+584556046-01-01T00:00:00Z", "+999999999-12-31T23:59:59Z");
    }

    static Stream<Arguments> atTheLimits() {
        return forEachField("2000-01-01T00:00:00Z", "2100-12-31T23:59:59.999999Z");
    }

    private static Stream<Arguments> forEachField(final String... values) {
        return Stream.of(
                        List.of("exercise", "updatedAt"), List.of("exercise", "deletedAt"),
                        List.of("plan", "updatedAt"), List.of("plan", "deletedAt"),
                        List.of("workout", "startedAt"), List.of("workout", "finishedAt"),
                        List.of("workout", "updatedAt"), List.of("workout", "deletedAt"))
                .flatMap(field -> Stream.of(values).map(value -> Arguments.of(field.get(0), field.get(1), value)));
    }

    private SyncResponse send(final String type, final String field, final String jsonValue) {
        final String body = "{\"cursor\":0,\"changes\":{\"" + type + "s\":[" + record(type, ID, field, jsonValue) + ","
                + record(type, VALID_ID, field, VALID_TIME) + "]}}";
        return client.post().uri("/workout/sync").contentType(MediaType.APPLICATION_JSON).bodyValue(body).exchange()
                .expectStatus().isOk()
                .expectBody(SyncResponse.class).returnResult().getResponseBody();
    }

    private List<UUID> storedIds(final String table) {
        return jdbc.sql("SELECT id FROM workout." + table).query(UUID.class).list();
    }

    private static String record(final String type, final UUID id, final String field, final String jsonValue) {
        final String json = switch (type) {
            case "exercise" -> "{\"id\":\"%s\",\"name\":\"Dips\",\"updatedAt\":%s,\"deletedAt\":%s}";
            case "plan" -> "{\"id\":\"%s\",\"name\":\"Plan\",\"position\":0,\"exercises\":[],\"updatedAt\":%s,\"deletedAt\":%s}";
            case "workout" -> "{\"id\":\"%s\",\"planName\":\"Plan\",\"exercises\":[],\"updatedAt\":%s,\"deletedAt\":%s,"
                    + "\"startedAt\":%s,\"finishedAt\":%s}";
            default -> throw new IllegalArgumentException(type);
        };
        return json.formatted(id, value("updatedAt", field, jsonValue), value("deletedAt", field, jsonValue),
                value("startedAt", field, jsonValue), value("finishedAt", field, jsonValue));
    }

    private static String value(final String name, final String field, final String jsonValue) {
        return name.equals(field) ? jsonValue : VALID_TIME;
    }
}
