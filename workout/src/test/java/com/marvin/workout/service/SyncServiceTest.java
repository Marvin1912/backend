package com.marvin.workout.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
import com.marvin.workout.repository.RevisionRepository.RecordType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@ExtendWith(OutputCaptureExtension.class)
class SyncServiceTest extends AbstractWorkoutDatabaseTest {

    private static final Instant T1 = Instant.parse("2027-01-01T10:00:00Z");
    private static final Instant T2 = Instant.parse("2027-01-01T11:00:00Z");
    private static final Instant T3 = Instant.parse("2027-01-01T12:00:00Z");

    @Autowired
    private SyncService service;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void storesAndReturnsAllTypes() {
        final ExerciseDTO exercise = new ExerciseDTO(UUID.randomUUID(), "Bankdrücken", "Griff eng", UUID.randomUUID(), T1, null);
        final PlanDTO plan = new PlanDTO(UUID.randomUUID(), "Oberkörper", 0, List.of(planExercise(8), planExercise(12)), T2, null);
        final WorkoutDTO workout = new WorkoutDTO(UUID.randomUUID(), plan.id(), "Oberkörper", T1, T2,
                List.of(new WorkoutExerciseDTO(exercise.id(), "Bankdrücken",
                                List.of(new WorkoutSetDTO(8, new BigDecimal("62.5")), new WorkoutSetDTO(6, null))),
                        new WorkoutExerciseDTO(UUID.randomUUID(), "Klimmzug", List.of(new WorkoutSetDTO(5, null)))),
                T3, null);

        final SyncResponse sent = send(List.of(exercise), List.of(plan), List.of(workout));
        final SyncResponse received = fetch(0);

        assertThat(sent.results()).extracting(SyncResultDTO::id).containsExactly(exercise.id(), plan.id(), workout.id());
        assertThat(sent.results()).extracting(SyncResultDTO::status).containsOnly(SyncStatus.APPLIED);
        assertThat(received.changes())
                .usingRecursiveComparison()
                .withComparatorForType(BigDecimal::compareTo, BigDecimal.class)
                .isEqualTo(new SyncChangesDTO(List.of(exercise), List.of(plan), List.of(workout)));
        assertThat(received.hasMore()).isFalse();
    }

    @Test
    void repeatedChangeKeepsRevision() {
        final ExerciseDTO exercise = exercise("Kniebeuge", T1);

        final SyncResponse first = send(exercise);
        final long revision = revision(exercise.id());
        final SyncResponse second = send(exercise);

        assertThat(first.results()).extracting(SyncResultDTO::status).containsExactly(SyncStatus.APPLIED);
        assertThat(second.results()).extracting(SyncResultDTO::status).containsExactly(SyncStatus.APPLIED);
        assertThat(revision(exercise.id())).isEqualTo(revision);
    }

    @Test
    void resendWithNanosecondsKeepsRevision() {
        final ExerciseDTO exercise = exercise("Kniebeuge", Instant.parse("2027-01-01T10:00:00.123456789Z"));

        send(exercise);
        final long revision = revision(exercise.id());
        final SyncResponse second = send(exercise);

        assertThat(second.results()).extracting(SyncResultDTO::status).containsExactly(SyncStatus.APPLIED);
        assertThat(revision(exercise.id())).isEqualTo(revision);
    }

    @Test
    void newerChangeReplacesWholePlan() {
        final UUID id = UUID.randomUUID();
        send(List.of(), List.of(new PlanDTO(id, "Beine", 0, List.of(planExercise(5), planExercise(6), planExercise(7)), T1, null)),
                List.of());
        final PlanDTO smaller = new PlanDTO(id, "Beine kurz", 1, List.of(planExercise(10)), T2, null);

        send(List.of(), List.of(smaller), List.of());

        assertThat(count("plan_exercise")).isEqualTo(1);
        assertThat(count("plan_set")).isEqualTo(3);
        assertThat(fetch(0).changes().plans())
                .usingRecursiveComparison()
                .withComparatorForType(BigDecimal::compareTo, BigDecimal.class)
                .isEqualTo(List.of(smaller));
    }

    @Test
    void newerChangeReplacesWholeWorkout() {
        final UUID id = UUID.randomUUID();
        final WorkoutExerciseDTO performed = new WorkoutExerciseDTO(UUID.randomUUID(), "Rudern", List.of(new WorkoutSetDTO(8, null)));
        send(List.of(), List.of(), List.of(new WorkoutDTO(id, null, "Rücken", T1, T1, List.of(performed, performed), T1, null)));

        send(List.of(), List.of(), List.of(new WorkoutDTO(id, null, "Rücken", T1, T2, List.of(performed), T2, null)));

        assertThat(count("workout_exercise")).isEqualTo(1);
        assertThat(count("workout_set")).isEqualTo(1);
    }

    @Test
    void olderChangeIsStale() {
        final UUID id = UUID.randomUUID();
        final ExerciseDTO newer = new ExerciseDTO(id, "Neu", null, null, T2, null);
        send(newer);

        final SyncResponse response = send(new ExerciseDTO(id, "Alt", null, null, T1, null));

        assertThat(response.results()).extracting(SyncResultDTO::status).containsExactly(SyncStatus.STALE);
        assertThat(response.changes().exercises()).containsExactly(newer);
    }

    @Test
    void deletionWinsOverOlderChange() {
        final UUID id = UUID.randomUUID();
        send(new ExerciseDTO(id, "Dips", null, null, T2, T2));

        final SyncResponse response = send(new ExerciseDTO(id, "Dips geändert", null, null, T1, null));

        assertThat(response.results()).extracting(SyncResultDTO::status).containsExactly(SyncStatus.STALE);
        assertThat(response.changes().exercises()).containsExactly(new ExerciseDTO(id, "Dips", null, null, T2, T2));
    }

    @Test
    void invalidEntryDoesNotBlockOthers() {
        final SyncResponse response = send(List.of(exercise("A", T1), exercise("", T1), exercise("B", T1)), List.of(), List.of());

        assertThat(response.results()).extracting(SyncResultDTO::status)
                .containsExactly(SyncStatus.APPLIED, SyncStatus.REJECTED, SyncStatus.APPLIED);
        assertThat(response.results().get(1).reason()).isEqualTo("Name muss 1 bis 120 Zeichen lang sein");
        assertThat(count("exercise")).isEqualTo(2);
    }

    @Test
    void databaseErrorDoesNotBlockOthers(final CapturedOutput output) {
        final ExerciseDTO unstorable = exercise("Null\u0000Zeichen", T1);

        final SyncResponse response = send(List.of(exercise("A", T1), unstorable, exercise("B", T1)), List.of(), List.of());

        assertThat(response.results()).extracting(SyncResultDTO::status)
                .containsExactly(SyncStatus.APPLIED, SyncStatus.REJECTED, SyncStatus.APPLIED);
        assertThat(response.results().get(1)).isEqualTo(new SyncResultDTO(unstorable.id(), SyncStatus.REJECTED, "Speichern fehlgeschlagen"));
        assertThat(count("exercise")).isEqualTo(2);
        assertThat(output).contains("ERROR").contains("Storing record " + unstorable.id() + " failed");
    }

    @Test
    void rejectsTooPreciseWeight() {
        final PlanDTO plan = new PlanDTO(UUID.randomUUID(), "Plan", 0,
                List.of(new PlanExerciseDTO(UUID.randomUUID(), List.of(new PlanSetDTO(8, new BigDecimal("62.555"))))), T1, null);

        final SyncResponse response = send(List.of(), List.of(plan), List.of());

        assertThat(response.results()).extracting(SyncResultDTO::status).containsExactly(SyncStatus.REJECTED);
        assertThat(response.results().get(0).reason()).isEqualTo("Gewicht darf höchstens 2 Nachkommastellen haben");
        assertThat(count("plan")).isZero();
    }

    @Test
    void rejectsNullElements() {
        final PlanDTO nullExercise = new PlanDTO(UUID.randomUUID(), "Plan", 0, Arrays.asList((PlanExerciseDTO) null), T1, null);
        final WorkoutDTO nullSet = new WorkoutDTO(UUID.randomUUID(), null, "Plan", T1, T2,
                List.of(new WorkoutExerciseDTO(UUID.randomUUID(), "Rudern", Arrays.asList((WorkoutSetDTO) null))), T2, null);

        final SyncResponse response = send(Arrays.asList((ExerciseDTO) null), List.of(nullExercise), List.of(nullSet));

        assertThat(response.results()).containsExactly(
                new SyncResultDTO(null, SyncStatus.REJECTED, "Eintrag fehlt"),
                new SyncResultDTO(nullExercise.id(), SyncStatus.REJECTED, "Übung fehlt"),
                new SyncResultDTO(nullSet.id(), SyncStatus.REJECTED, "Satz fehlt"));
    }

    @Test
    void missingChangesCountAsEmpty() {
        assertThat(service.sync(new SyncRequest(0, null)).results()).isEmpty();
        assertThat(service.sync(new SyncRequest(0, new SyncChangesDTO(null, null, null))).results()).isEmpty();
    }

    @Test
    void returnsOnlyNewerThanCursor() {
        final long cursor = send(exercise("Erste", T1)).cursor();
        final ExerciseDTO second = exercise("Zweite", T1);
        send(second);

        final SyncResponse response = fetch(cursor);

        assertThat(response.changes().exercises()).containsExactly(second);
    }

    @Test
    void pagesThroughLargeBacklog() {
        for (int call = 0; call < 3; call++) {
            send(IntStream.range(0, 40).mapToObj(index -> exercise("Übung " + index, T1)).toList(), List.of(), List.of());
        }

        final List<Integer> pageSizes = new ArrayList<>();
        final Set<UUID> ids = new HashSet<>();
        SyncResponse page = fetch(0);
        collect(page, pageSizes, ids);
        while (page.hasMore()) {
            page = fetch(page.cursor());
            collect(page, pageSizes, ids);
        }

        assertThat(pageSizes).containsExactly(50, 50, 20);
        assertThat(ids).hasSize(120);
    }

    @Test
    void pageBoundariesRunThroughMixedTypes() {
        final List<UUID> sentOrder = new ArrayList<>();
        for (int call = 0; call < 3; call++) {
            final List<ExerciseDTO> exercises = IntStream.range(0, 14).mapToObj(index -> exercise("Übung " + index, T1)).toList();
            final List<PlanDTO> plans = IntStream.range(0, 13)
                    .mapToObj(index -> new PlanDTO(UUID.randomUUID(), "Plan " + index, index, List.of(planExercise(8)), T1, null))
                    .toList();
            final List<WorkoutDTO> workouts = IntStream.range(0, 13)
                    .mapToObj(index -> new WorkoutDTO(UUID.randomUUID(), null, "Training " + index, T1, T2,
                            List.of(new WorkoutExerciseDTO(UUID.randomUUID(), "Rudern", List.of(new WorkoutSetDTO(8, null)))), T1, null))
                    .toList();
            send(exercises, plans, workouts).results().forEach(result -> sentOrder.add(result.id()));
        }

        final SyncResponse first = fetch(0);
        final SyncResponse second = fetch(first.cursor());
        final SyncResponse third = fetch(second.cursor());

        assertThat(ids(first)).containsExactlyInAnyOrderElementsOf(sentOrder.subList(0, 50));
        assertThat(ids(second)).containsExactlyInAnyOrderElementsOf(sentOrder.subList(50, 100));
        assertThat(ids(third)).containsExactlyInAnyOrderElementsOf(sentOrder.subList(100, 120));
        assertThat(List.of(first.hasMore(), second.hasMore(), third.hasMore())).containsExactly(true, true, false);
        assertThat(second.changes().exercises()).isNotEmpty();
        assertThat(second.changes().plans()).isNotEmpty().allSatisfy(plan -> assertThat(plan.exercises()).hasSize(1));
        assertThat(second.changes().workouts()).isNotEmpty().allSatisfy(workout -> assertThat(workout.exercises()).hasSize(1));
    }

    @Test
    void storedChangeSurvivesRollbackOfSurroundingTransaction() {
        final ExerciseDTO exercise = exercise("Kniebeuge", T1);

        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            send(exercise);
            status.setRollbackOnly();
        });

        assertThat(count("exercise")).isEqualTo(1);
    }

    @Test
    void emptyPageKeepsCursor() {
        final long cursor = send(exercise("Kniebeuge", T1)).cursor();

        final SyncResponse response = fetch(cursor);

        assertThat(response.cursor()).isEqualTo(cursor);
        assertThat(response.hasMore()).isFalse();
        assertThat(ids(response)).isEmpty();
    }

    @Test
    void cursorAboveHighestRevisionIsReset() {
        final SyncResponse response = fetch(7);

        assertThat(response.cursor()).isZero();
        assertThat(response.hasMore()).isFalse();
    }

    @ParameterizedTest
    @EnumSource(RecordType.class)
    void cursorAboveHighestRevisionOfStoredRecordsIsReset(final RecordType newest) {
        final ExerciseDTO exercise = exercise("Kniebeuge", T1);
        final PlanDTO plan = new PlanDTO(UUID.randomUUID(), "Beine", 0, List.of(), T1, null);
        final WorkoutDTO workout = new WorkoutDTO(UUID.randomUUID(), null, "Beine", T1, T2, List.of(), T2, null);
        send(List.of(exercise), List.of(plan), List.of(workout));
        final SyncResponse last = switch (newest) {
            case EXERCISE -> send(new ExerciseDTO(exercise.id(), "Kniebeuge", null, null, T3, null));
            case PLAN -> send(List.of(), List.of(new PlanDTO(plan.id(), "Beine", 0, List.of(), T3, null)), List.of());
            case WORKOUT -> send(List.of(), List.of(), List.of(new WorkoutDTO(workout.id(), null, "Beine", T1, T2, List.of(), T3, null)));
            default -> throw new IllegalStateException();
        };

        final SyncResponse response = fetch(last.cursor() + 5);

        assertThat(response.cursor()).isEqualTo(last.cursor());
        assertThat(response.hasMore()).isFalse();
        assertThat(ids(response)).isEmpty();
    }

    @Test
    void acceptsExactlyFiftyChanges() {
        final List<ExerciseDTO> exercises = IntStream.range(0, 50).mapToObj(index -> exercise("Übung " + index, T1)).toList();

        final SyncResponse response = send(exercises, List.of(), List.of());

        assertThat(response.results()).hasSize(50).extracting(SyncResultDTO::status).containsOnly(SyncStatus.APPLIED);
        assertThat(count("exercise")).isEqualTo(50);
    }

    @Test
    void rejectedEntriesAreLogged(final CapturedOutput output) {
        final ExerciseDTO invalid = exercise("a".repeat(121), T1);

        send(invalid);

        assertThat(output.getOut().lines().filter(line -> line.contains("WARN") && line.contains(invalid.id().toString())))
                .singleElement().asString()
                .contains("Rejected record " + invalid.id() + ": Name muss 1 bis 120 Zeichen lang sein")
                .doesNotContain(invalid.name());
    }

    @Test
    void rejectsMoreThanFiftyChanges() {
        final List<ExerciseDTO> exercises = IntStream.range(0, 51).mapToObj(index -> exercise("Übung " + index, T1)).toList();

        assertThatThrownBy(() -> send(exercises, List.of(), List.of())).isInstanceOf(IllegalArgumentException.class);
        assertThat(count("exercise")).isZero();
    }

    @Test
    void concurrentSyncsLoseNoRevision() throws Exception {
        // Delays every insert by a random time after its revision was assigned, so that without serialisation
        // higher revisions regularly become visible before lower ones.
        jdbc.sql("CREATE OR REPLACE FUNCTION workout.test_delay() RETURNS trigger LANGUAGE plpgsql AS "
                + "'BEGIN PERFORM pg_sleep(random() * 0.02); RETURN NEW; END'").update();
        jdbc.sql("CREATE TRIGGER test_delay BEFORE INSERT ON workout.exercise FOR EACH ROW EXECUTE FUNCTION workout.test_delay()")
                .update();
        final ExecutorService executor = Executors.newFixedThreadPool(4);
        try {
            final Set<UUID> sent = new HashSet<>();
            final List<Future<?>> writers = new ArrayList<>();
            for (int thread = 0; thread < 4; thread++) {
                final List<ExerciseDTO> exercises = IntStream.range(0, 25).mapToObj(index -> exercise("Übung " + index, T1)).toList();
                exercises.forEach(exercise -> sent.add(exercise.id()));
                writers.add(executor.submit(() -> exercises.forEach(this::send)));
            }

            final Set<UUID> received = new HashSet<>();
            long cursor = 0;
            boolean writing = true;
            boolean hasMore = true;
            while (writing || hasMore) {
                writing = !writers.stream().allMatch(Future::isDone);
                final SyncResponse page = fetch(cursor);
                page.changes().exercises().forEach(exercise -> received.add(exercise.id()));
                cursor = page.cursor();
                hasMore = page.hasMore();
            }
            for (final Future<?> writer : writers) {
                writer.get(30, TimeUnit.SECONDS);
            }

            assertThat(received).hasSize(100).containsExactlyInAnyOrderElementsOf(sent);
        } finally {
            executor.shutdownNow();
            jdbc.sql("DROP TRIGGER test_delay ON workout.exercise").update();
            jdbc.sql("DROP FUNCTION workout.test_delay()").update();
        }
    }

    private static ExerciseDTO exercise(final String name, final Instant updatedAt) {
        return new ExerciseDTO(UUID.randomUUID(), name, null, null, updatedAt, null);
    }

    private static PlanExerciseDTO planExercise(final int reps) {
        return new PlanExerciseDTO(UUID.randomUUID(), List.of(
                new PlanSetDTO(reps, new BigDecimal("40")), new PlanSetDTO(reps, null), new PlanSetDTO(reps, new BigDecimal("42.25"))));
    }

    private static void collect(final SyncResponse page, final List<Integer> pageSizes, final Set<UUID> ids) {
        pageSizes.add(page.changes().exercises().size());
        page.changes().exercises().forEach(exercise -> ids.add(exercise.id()));
    }

    private static List<UUID> ids(final SyncResponse page) {
        final List<UUID> ids = new ArrayList<>();
        page.changes().exercises().forEach(exercise -> ids.add(exercise.id()));
        page.changes().plans().forEach(plan -> ids.add(plan.id()));
        page.changes().workouts().forEach(workout -> ids.add(workout.id()));
        return ids;
    }

    private SyncResponse send(final ExerciseDTO exercise) {
        return send(List.of(exercise), List.of(), List.of());
    }

    private SyncResponse send(final List<ExerciseDTO> exercises, final List<PlanDTO> plans, final List<WorkoutDTO> workouts) {
        return service.sync(new SyncRequest(0, new SyncChangesDTO(exercises, plans, workouts)));
    }

    private SyncResponse fetch(final long cursor) {
        return service.sync(new SyncRequest(cursor, new SyncChangesDTO(List.of(), List.of(), List.of())));
    }

    private long revision(final UUID id) {
        return jdbc.sql("SELECT revision FROM workout.exercise WHERE id = ?").param(id).query(Long.class).single();
    }

    private int count(final String table) {
        return jdbc.sql("SELECT count(*) FROM workout." + table).query(Integer.class).single();
    }
}
