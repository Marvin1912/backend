package com.marvin.workout.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.marvin.workout.AbstractWorkoutDatabaseTest;
import com.marvin.workout.dto.ExerciseDTO;
import com.marvin.workout.dto.PlanDTO;
import com.marvin.workout.dto.PlanExerciseDTO;
import com.marvin.workout.dto.PlanSetDTO;
import com.marvin.workout.dto.SyncChangesDTO;
import com.marvin.workout.dto.SyncRequest;
import com.marvin.workout.dto.SyncResponse;
import com.marvin.workout.dto.SyncResultDTO;
import com.marvin.workout.dto.SyncStatus;
import com.marvin.workout.dto.WorkoutDTO;
import com.marvin.workout.dto.WorkoutExerciseDTO;
import com.marvin.workout.dto.WorkoutSetDTO;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;

/** Tests for what exactly ends up in the database when records are stored, replaced and resent. */
class SyncPersistenceTest extends AbstractWorkoutDatabaseTest {

    private static final Instant T1 = Instant.parse("2027-01-01T10:00:00Z");
    private static final Instant T2 = Instant.parse("2027-01-01T11:00:00Z");
    private static final Instant T3 = Instant.parse("2027-01-01T12:00:00Z");

    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID SQUAT = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    private static final UUID LUNGE = UUID.fromString("00000000-0000-0000-0000-00000000000b");
    private static final UUID PRESS = UUID.fromString("00000000-0000-0000-0000-00000000000c");

    @Autowired
    private SyncService service;

    @Test
    void laterOfTwoVersionsInOneBatchWins() {
        final PlanDTO older = plan("Alt", T1, planExercise(SQUAT, 5, 6), planExercise(LUNGE, 7));
        final PlanDTO newer = plan("Neu", T2, planExercise(LUNGE, 8, 9, 10));

        final SyncResponse response = sendPlans(older, newer);

        assertThat(response.results()).extracting(SyncResultDTO::status).containsExactly(SyncStatus.APPLIED, SyncStatus.APPLIED);
        assertThat(response.changes().plans()).containsExactly(newer);
        assertThat(rows("SELECT position || ':' || exercise_id FROM workout.plan_exercise ORDER BY position")).containsExactly("0:" + LUNGE);
        assertThat(count("plan_set")).isEqualTo(3);
    }

    @Test
    void earlierVersionAfterLaterOneInOneBatchIsStale() {
        final PlanDTO newer = plan("Neu", T2, planExercise(SQUAT, 5));

        final SyncResponse response = sendPlans(newer, plan("Alt", T1, planExercise(LUNGE, 6, 7)));

        assertThat(response.results()).extracting(SyncResultDTO::status).containsExactly(SyncStatus.APPLIED, SyncStatus.STALE);
        assertThat(response.changes().plans()).containsExactly(newer);
    }

    @Test
    void sameVersionTwiceInOneBatchGetsOneRevision() {
        final long before = nextRevision();
        final WorkoutDTO workout = workout("Beine", T1, workoutExercise(SQUAT, "Kniebeuge", 5, 6));

        final SyncResponse response = sendWorkouts(workout, workout);

        assertThat(response.results()).extracting(SyncResultDTO::status).containsExactly(SyncStatus.APPLIED, SyncStatus.APPLIED);
        assertThat(response.changes().workouts()).containsExactly(workout);
        assertThat(response.cursor()).isEqualTo(before + 1);
        assertThat(nextRevision()).isEqualTo(before + 2);
    }

    @Test
    void replacesPlanByFewerReorderedExercisesAndSets() {
        sendPlans(plan("Beine", T1, planExercise(SQUAT, 5, 6, 7), planExercise(LUNGE, 8, 9), planExercise(PRESS, 10)));
        final PlanDTO replacement = plan("Beine", T2, planExercise(PRESS, 12, 11), planExercise(SQUAT, 7));

        final SyncResponse response = sendPlans(replacement);

        assertThat(response.changes().plans()).containsExactly(replacement);
        assertThat(rows("SELECT position || ':' || exercise_id FROM workout.plan_exercise ORDER BY position"))
                .containsExactly("0:" + PRESS, "1:" + SQUAT);
        assertThat(rows("SELECT exercise_position || ':' || position || ':' || target_reps FROM workout.plan_set "
                + "ORDER BY exercise_position, position")).containsExactly("0:0:12", "0:1:11", "1:0:7");
    }

    @Test
    void replacesWorkoutByMoreReorderedExercisesAndSets() {
        sendWorkouts(workout("Beine", T1, workoutExercise(SQUAT, "Kniebeuge", 5, 6), workoutExercise(LUNGE, "Ausfallschritt", 8)));
        final WorkoutDTO replacement = workout("Beine", T2, workoutExercise(LUNGE, "Ausfallschritt", 9, 8),
                workoutExercise(SQUAT, "Kniebeuge tief", 6, 5, 4), workoutExercise(SQUAT, "Kniebeuge"));

        final SyncResponse response = sendWorkouts(replacement);

        assertThat(response.changes().workouts()).containsExactly(replacement);
        assertThat(rows("SELECT position || ':' || exercise_id || ':' || exercise_name FROM workout.workout_exercise ORDER BY position"))
                .containsExactly("0:" + LUNGE + ":Ausfallschritt", "1:" + SQUAT + ":Kniebeuge tief", "2:" + SQUAT + ":Kniebeuge");
        assertThat(rows("SELECT exercise_position || ':' || position || ':' || reps FROM workout.workout_set "
                + "ORDER BY exercise_position, position")).containsExactly("0:0:9", "0:1:8", "1:0:6", "1:1:5", "1:2:4");
    }

    @Test
    void replacingOneRecordKeepsChildrenOfOthers() {
        final WorkoutDTO other = new WorkoutDTO(UUID.randomUUID(), null, "Arme", T1, T1,
                List.of(workoutExercise(PRESS, "Drücken", 5, 6)), T1, null);
        sendWorkouts(other, workout("Beine", T1, workoutExercise(SQUAT, "Kniebeuge", 5)));
        final WorkoutDTO replacement = workout("Beine", T2);

        assertThat(sendWorkouts(replacement).changes().workouts()).containsExactly(other, replacement);
    }

    @Test
    void failedReplacementKeepsStoredWorkoutAndDoesNotBlockOthers() {
        final WorkoutDTO stored = workout("Beine", T1, workoutExercise(SQUAT, "Kniebeuge", 5, 6), workoutExercise(LUNGE, "Schritt", 7));
        final long cursor = sendWorkouts(stored).cursor();
        final WorkoutDTO unstorable = workout("Neu", T2, workoutExercise(PRESS, "Drücken", 1), workoutExercise(LUNGE, "Null\u0000Zeichen", 2));
        final WorkoutDTO other = new WorkoutDTO(UUID.randomUUID(), null, "Arme", T1, T1, List.of(), T1, null);

        final SyncResponse response = sendWorkouts(unstorable, other);

        assertThat(response.results()).containsExactly(
                new SyncResultDTO(ID, SyncStatus.REJECTED, "Speichern fehlgeschlagen"),
                new SyncResultDTO(other.id(), SyncStatus.APPLIED, null));
        assertThat(response.changes().workouts()).containsExactly(stored, other);
        assertThat(fetch(cursor).changes().workouts()).containsExactly(other);
    }

    // PostgreSQL stores timestamps up to the year 294276 only.
    @ParameterizedTest
    @ValueSource(strings = {"+300000-01-01T00:00:00Z", "+999999999-12-31T23:59:59Z"})
    void rejectsTimestampAboveDatabaseRange(final String updatedAt) {
        final ExerciseDTO other = new ExerciseDTO(UUID.randomUUID(), "Dips", null, null, T1, null);

        final SyncResponse response = sendExercises(new ExerciseDTO(ID, "Dips", null, null, Instant.parse(updatedAt), null), other);

        assertThat(response.results()).containsExactly(
                new SyncResultDTO(ID, SyncStatus.REJECTED, "Speichern fehlgeschlagen"),
                new SyncResultDTO(other.id(), SyncStatus.APPLIED, null));
        assertThat(response.changes().exercises()).containsExactly(other);
    }

    @ParameterizedTest
    @ValueSource(strings = {"2027-07-01T10:00:00.123456Z", "2027-03-28T01:30:00.000001Z", "1969-12-31T23:59:59.999999Z", "-0044-03-15T12:00:00Z"})
    void keepsMicrosecondsOfTimestamps(final String value) {
        final Instant timestamp = Instant.parse(value);
        final WorkoutDTO workout = new WorkoutDTO(ID, null, "Beine", timestamp, timestamp, List.of(), timestamp, timestamp);

        assertThat(sendWorkouts(workout).changes().workouts()).containsExactly(workout);
        if (timestamp.isAfter(Instant.EPOCH)) {
            assertThat(rows("SELECT started_at = '" + value + "' AND finished_at = started_at AND updated_at = started_at "
                    + "AND deleted_at = started_at FROM workout.workout")).containsExactly("t");
        }
    }

    @Test
    void truncatesNanosecondsInsteadOfRounding() {
        sendExercises(new ExerciseDTO(ID, "Dips", null, null, Instant.parse("2027-01-01T10:00:00.123456999Z"), null));

        assertThat(fetch(0).changes().exercises()).extracting(ExerciseDTO::updatedAt)
                .containsExactly(Instant.parse("2027-01-01T10:00:00.123456Z"));
    }

    @Test
    void newerChangeClearsOptionalValues() {
        sendExercises(new ExerciseDTO(ID, "Dips", "Notiz", UUID.randomUUID(), T1, T1));
        final ExerciseDTO cleared = new ExerciseDTO(ID, "Dips", null, null, T2, null);

        assertThat(sendExercises(cleared).changes().exercises()).containsExactly(cleared);
    }

    @Test
    void recordsAreReturnedInOrderOfTheirLastChange() {
        final ExerciseDTO first = new ExerciseDTO(ID, "A", null, null, T1, null);
        final ExerciseDTO second = new ExerciseDTO(UUID.randomUUID(), "B", null, null, T1, null);
        final ExerciseDTO third = new ExerciseDTO(UUID.randomUUID(), "C", null, null, T1, null);
        sendExercises(third, first, second);
        final ExerciseDTO changed = new ExerciseDTO(third.id(), "C neu", null, null, T3, null);

        assertThat(sendExercises(changed).changes().exercises()).containsExactly(first, second, changed);
    }

    @Test
    void simultaneousFirstUploadsOfOneRecordStoreItOnce() throws Exception {
        final long before = nextRevision();
        final WorkoutDTO workout = workout("Beine", T1, workoutExercise(SQUAT, "Kniebeuge", 5, 6));
        // Keeps the first transaction open long enough for the others to overlap with it.
        jdbc.sql("CREATE OR REPLACE FUNCTION workout.test_delay_workout() RETURNS trigger LANGUAGE plpgsql AS "
                + "'BEGIN PERFORM pg_sleep(0.3); RETURN NEW; END'").update();
        jdbc.sql("CREATE TRIGGER test_delay BEFORE INSERT ON workout.workout FOR EACH ROW EXECUTE FUNCTION workout.test_delay_workout()")
                .update();
        final ExecutorService executor = Executors.newFixedThreadPool(4);
        try {
            final Callable<SyncResponse> upload = () -> sendWorkouts(workout);
            final List<SyncStatus> statuses = new ArrayList<>();
            for (final Future<SyncResponse> response : executor.invokeAll(Collections.nCopies(4, upload), 30, TimeUnit.SECONDS)) {
                statuses.add(response.get().results().get(0).status());
            }

            assertThat(statuses).hasSize(4).containsOnly(SyncStatus.APPLIED);
            assertThat(fetch(0).changes().workouts()).containsExactly(workout);
            assertThat(fetch(0).cursor()).isEqualTo(before + 1);
        } finally {
            executor.shutdownNow();
            jdbc.sql("DROP TRIGGER test_delay ON workout.workout").update();
            jdbc.sql("DROP FUNCTION workout.test_delay_workout()").update();
        }
    }

    private static PlanDTO plan(final String name, final Instant updatedAt, final PlanExerciseDTO... exercises) {
        return new PlanDTO(ID, name, 0, List.of(exercises), updatedAt, null);
    }

    private static PlanExerciseDTO planExercise(final UUID id, final int... reps) {
        final List<PlanSetDTO> sets = new ArrayList<>();
        for (final int value : reps) {
            sets.add(new PlanSetDTO(value, new BigDecimal(value + ".25")));
        }
        return new PlanExerciseDTO(id, sets);
    }

    private static WorkoutDTO workout(final String planName, final Instant updatedAt, final WorkoutExerciseDTO... exercises) {
        return new WorkoutDTO(ID, null, planName, T1, T1, List.of(exercises), updatedAt, null);
    }

    private static WorkoutExerciseDTO workoutExercise(final UUID id, final String name, final int... reps) {
        final List<WorkoutSetDTO> sets = new ArrayList<>();
        for (final int value : reps) {
            sets.add(new WorkoutSetDTO(value, new BigDecimal(value + ".25")));
        }
        return new WorkoutExerciseDTO(id, name, sets);
    }

    private SyncResponse sendExercises(final ExerciseDTO... exercises) {
        return service.sync(new SyncRequest(0, new SyncChangesDTO(List.of(exercises), null, null)));
    }

    private SyncResponse sendPlans(final PlanDTO... plans) {
        return service.sync(new SyncRequest(0, new SyncChangesDTO(null, List.of(plans), null)));
    }

    private SyncResponse sendWorkouts(final WorkoutDTO... workouts) {
        return service.sync(new SyncRequest(0, new SyncChangesDTO(null, null, List.of(workouts))));
    }

    private SyncResponse fetch(final long cursor) {
        return service.sync(new SyncRequest(cursor, null));
    }

    private long nextRevision() {
        return jdbc.sql("SELECT nextval('workout.revision_seq')").query(Long.class).single();
    }

    private List<String> rows(final String sql) {
        return jdbc.sql(sql).query(String.class).list();
    }

    private int count(final String table) {
        return jdbc.sql("SELECT count(*) FROM workout." + table).query(Integer.class).single();
    }
}
