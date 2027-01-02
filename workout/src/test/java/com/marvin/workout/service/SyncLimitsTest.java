package com.marvin.workout.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import com.marvin.workout.AbstractWorkoutDatabaseTest;
import com.marvin.workout.dto.ExerciseDTO;
import com.marvin.workout.dto.PlanDTO;
import com.marvin.workout.dto.PlanExerciseDTO;
import com.marvin.workout.dto.PlanSetDTO;
import com.marvin.workout.dto.SyncChangesDTO;
import com.marvin.workout.dto.SyncRequest;
import com.marvin.workout.dto.SyncResultDTO;
import com.marvin.workout.dto.SyncStatus;
import com.marvin.workout.dto.WorkoutDTO;
import com.marvin.workout.dto.WorkoutExerciseDTO;
import com.marvin.workout.dto.WorkoutSetDTO;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;

class SyncLimitsTest extends AbstractWorkoutDatabaseTest {

    private static final Instant T = Instant.parse("2027-01-01T10:00:00Z");
    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    private static final String NAME = "Name muss 1 bis 120 Zeichen lang sein";
    private static final String NOTE = "Notiz darf höchstens 1000 Zeichen lang sein";
    private static final String PLAN_NAME = "Planname muss 1 bis 120 Zeichen lang sein";
    private static final String EXERCISE_NAME = "Übungsname muss 1 bis 120 Zeichen lang sein";
    private static final String PLAN_EXERCISES = "Höchstens 50 Übungen je Plan erlaubt";
    private static final String WORKOUT_EXERCISES = "Höchstens 50 Übungen je Training erlaubt";
    private static final String SETS = "Höchstens 50 Sätze je Übung erlaubt";
    private static final String REPS = "Wiederholungen müssen zwischen 1 und 999 liegen";
    private static final String WEIGHT = "Gewicht muss zwischen 0 und 9999,99 liegen";

    @Autowired
    private SyncService service;

    @ParameterizedTest(name = "{0}")
    @MethodSource("valuesAtTheLimit")
    void acceptsValueAtTheLimit(final String description, final SyncChangesDTO changes) {
        assertThat(service.sync(new SyncRequest(0, changes)).results())
                .extracting(SyncResultDTO::status, SyncResultDTO::reason)
                .containsExactly(tuple(SyncStatus.APPLIED, null));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource({"valuesOutsideTheLimit", "missingRequiredFields"})
    void rejectsInvalidValue(final String description, final SyncChangesDTO changes, final String reason) {
        assertThat(service.sync(new SyncRequest(0, changes)).results())
                .extracting(SyncResultDTO::status, SyncResultDTO::reason)
                .containsExactly(tuple(SyncStatus.REJECTED, reason));
    }

    static Stream<Arguments> valuesAtTheLimit() {
        return Stream.of(
                arguments("exercise name 1", exercise(text(1), null)),
                arguments("exercise name 120", exercise(text(120), null)),
                arguments("note 1000", exercise("A", text(1000))),
                arguments("plan name 1", plan(text(1), planExercises(1))),
                arguments("plan name 120", plan(text(120), planExercises(1))),
                arguments("plan with 50 exercises", plan("A", planExercises(50))),
                arguments("plan exercise with 50 sets", planSets(Collections.nCopies(50, new PlanSetDTO(8, null)))),
                arguments("target reps 1", planSet(1, null)),
                arguments("target reps 999", planSet(999, null)),
                arguments("target weight 0", planSet(8, "0")),
                arguments("target weight 9999.99", planSet(8, "9999.99")),
                arguments("workout plan name 1", workout(text(1), workoutExercises(1))),
                arguments("workout plan name 120", workout(text(120), workoutExercises(1))),
                arguments("workout exercise name 1", workoutExercise(text(1))),
                arguments("workout exercise name 120", workoutExercise(text(120))),
                arguments("workout with 50 exercises", workout("A", workoutExercises(50))),
                arguments("workout exercise with 50 sets", workoutSets(Collections.nCopies(50, new WorkoutSetDTO(8, null)))),
                arguments("reps 1", workoutSet(1, null)),
                arguments("reps 999", workoutSet(999, null)),
                arguments("weight 0", workoutSet(8, "0")),
                arguments("weight 9999.99", workoutSet(8, "9999.99")));
    }

    static Stream<Arguments> valuesOutsideTheLimit() {
        return Stream.of(
                arguments("exercise name 0", exercise("", null), NAME),
                arguments("exercise name 121", exercise(text(121), null), NAME),
                arguments("note 1001", exercise("A", text(1001)), NOTE),
                arguments("plan name 0", plan("", planExercises(1)), NAME),
                arguments("plan name 121", plan(text(121), planExercises(1)), NAME),
                arguments("plan with 51 exercises", plan("A", planExercises(51)), PLAN_EXERCISES),
                arguments("plan exercise with 51 sets", planSets(Collections.nCopies(51, new PlanSetDTO(8, null))), SETS),
                arguments("target reps 0", planSet(0, null), REPS),
                arguments("target reps 1000", planSet(1000, null), REPS),
                arguments("target weight -0.01", planSet(8, "-0.01"), WEIGHT),
                arguments("target weight 10000", planSet(8, "10000"), WEIGHT),
                arguments("workout plan name 0", workout("", workoutExercises(1)), PLAN_NAME),
                arguments("workout plan name 121", workout(text(121), workoutExercises(1)), PLAN_NAME),
                arguments("workout exercise name 0", workoutExercise(""), EXERCISE_NAME),
                arguments("workout exercise name 121", workoutExercise(text(121)), EXERCISE_NAME),
                arguments("workout with 51 exercises", workout("A", workoutExercises(51)), WORKOUT_EXERCISES),
                arguments("workout exercise with 51 sets", workoutSets(Collections.nCopies(51, new WorkoutSetDTO(8, null))), SETS),
                arguments("reps 0", workoutSet(0, null), REPS),
                arguments("reps 1000", workoutSet(1000, null), REPS),
                arguments("weight -0.01", workoutSet(8, "-0.01"), WEIGHT),
                arguments("weight 10000", workoutSet(8, "10000"), WEIGHT));
    }

    static Stream<Arguments> missingRequiredFields() {
        return Stream.of(
                arguments("exercise without id", exercises(new ExerciseDTO(null, "A", null, null, T, null)), "ID fehlt"),
                arguments("exercise without name", exercise(null, null), "Name fehlt"),
                arguments("exercise without updatedAt", exercises(new ExerciseDTO(ID, "A", null, null, null, null)),
                        "Änderungszeitpunkt fehlt"),
                arguments("plan without id", plans(new PlanDTO(null, "A", 0, List.of(), T, null)), "ID fehlt"),
                arguments("plan without name", plan(null, List.of()), "Name fehlt"),
                arguments("plan without position", plans(new PlanDTO(ID, "A", null, List.of(), T, null)), "Position fehlt"),
                arguments("plan without exercises", plan("A", null), "Übungen fehlen"),
                arguments("plan without updatedAt", plans(new PlanDTO(ID, "A", 0, List.of(), null, null)), "Änderungszeitpunkt fehlt"),
                arguments("plan exercise without id", plan("A", List.of(new PlanExerciseDTO(null, List.of()))), "Übungs-ID fehlt"),
                arguments("plan exercise without sets", planSets(null), "Sätze fehlen"),
                arguments("plan set without reps", planSet(null, null), "Wiederholungen fehlen"),
                arguments("workout without id", workouts(new WorkoutDTO(null, null, "A", T, T, List.of(), T, null)), "ID fehlt"),
                arguments("workout without plan name", workout(null, List.of()), "Planname fehlt"),
                arguments("workout without start", workouts(new WorkoutDTO(ID, null, "A", null, T, List.of(), T, null)), "Startzeit fehlt"),
                arguments("workout without end", workouts(new WorkoutDTO(ID, null, "A", T, null, List.of(), T, null)), "Endzeit fehlt"),
                arguments("workout without exercises", workout("A", null), "Übungen fehlen"),
                arguments("workout without updatedAt", workouts(new WorkoutDTO(ID, null, "A", T, T, List.of(), null, null)),
                        "Änderungszeitpunkt fehlt"),
                arguments("workout exercise without id", workout("A", List.of(new WorkoutExerciseDTO(null, "A", List.of()))),
                        "Übungs-ID fehlt"),
                arguments("workout exercise without name", workoutExercise(null), "Übungsname fehlt"),
                arguments("workout exercise without sets", workoutSets(null), "Sätze fehlen"),
                arguments("workout set without reps", workoutSet(null, null), "Wiederholungen fehlen"));
    }

    private static String text(final int length) {
        return "a".repeat(length);
    }

    private static SyncChangesDTO exercises(final ExerciseDTO exercise) {
        return new SyncChangesDTO(List.of(exercise), null, null);
    }

    private static SyncChangesDTO plans(final PlanDTO plan) {
        return new SyncChangesDTO(null, List.of(plan), null);
    }

    private static SyncChangesDTO workouts(final WorkoutDTO workout) {
        return new SyncChangesDTO(null, null, List.of(workout));
    }

    private static SyncChangesDTO exercise(final String name, final String note) {
        return exercises(new ExerciseDTO(ID, name, note, null, T, null));
    }

    private static SyncChangesDTO plan(final String name, final List<PlanExerciseDTO> exercises) {
        return plans(new PlanDTO(ID, name, 0, exercises, T, null));
    }

    private static List<PlanExerciseDTO> planExercises(final int count) {
        return Collections.nCopies(count, new PlanExerciseDTO(ID, List.of()));
    }

    private static SyncChangesDTO planSets(final List<PlanSetDTO> sets) {
        return plan("A", List.of(new PlanExerciseDTO(ID, sets)));
    }

    private static SyncChangesDTO planSet(final Integer reps, final String weight) {
        return planSets(List.of(new PlanSetDTO(reps, weight == null ? null : new BigDecimal(weight))));
    }

    private static SyncChangesDTO workout(final String planName, final List<WorkoutExerciseDTO> exercises) {
        return workouts(new WorkoutDTO(ID, null, planName, T, T, exercises, T, null));
    }

    private static List<WorkoutExerciseDTO> workoutExercises(final int count) {
        return Collections.nCopies(count, new WorkoutExerciseDTO(ID, "A", List.of()));
    }

    private static SyncChangesDTO workoutExercise(final String name) {
        return workout("A", List.of(new WorkoutExerciseDTO(ID, name, List.of())));
    }

    private static SyncChangesDTO workoutSets(final List<WorkoutSetDTO> sets) {
        return workout("A", List.of(new WorkoutExerciseDTO(ID, "A", sets)));
    }

    private static SyncChangesDTO workoutSet(final Integer reps, final String weight) {
        return workoutSets(List.of(new WorkoutSetDTO(reps, weight == null ? null : new BigDecimal(weight))));
    }
}
