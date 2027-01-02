package com.marvin.workout.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.marvin.workout.AbstractWorkoutDatabaseTest;
import com.marvin.workout.dto.ExerciseDTO;
import com.marvin.workout.dto.PlanDTO;
import com.marvin.workout.dto.SyncChangesDTO;
import com.marvin.workout.dto.SyncRequest;
import com.marvin.workout.dto.WorkoutDTO;
import com.marvin.workout.repository.RevisionRepository.RecordType;
import com.marvin.workout.repository.RevisionRepository.RevisionRow;
import com.marvin.workout.service.SyncService;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class RevisionRepositoryTest extends AbstractWorkoutDatabaseTest {

    @Autowired
    private RevisionRepository revisions;

    @Autowired
    private SyncService service;

    @Test
    void findAfterReturnsTypeOfEachRecord() {
        final Instant now = Instant.parse("2027-01-01T10:00:00Z");
        final ExerciseDTO exercise = new ExerciseDTO(UUID.randomUUID(), "Dips", null, null, now, null);
        final PlanDTO plan = new PlanDTO(UUID.randomUUID(), "Plan", 0, List.of(), now, null);
        final WorkoutDTO workout = new WorkoutDTO(UUID.randomUUID(), null, "Plan", now, now, List.of(), now, null);
        service.sync(new SyncRequest(0, new SyncChangesDTO(List.of(exercise), List.of(plan), List.of(workout))));

        assertThat(revisions.findAfter(0, 10))
                .extracting(RevisionRow::type, RevisionRow::id)
                .containsExactly(tuple(RecordType.EXERCISE, exercise.id()), tuple(RecordType.PLAN, plan.id()),
                        tuple(RecordType.WORKOUT, workout.id()));
    }
}
