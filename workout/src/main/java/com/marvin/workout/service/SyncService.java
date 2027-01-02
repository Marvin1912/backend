package com.marvin.workout.service;

import com.marvin.workout.dto.ExerciseDTO;
import com.marvin.workout.dto.PlanDTO;
import com.marvin.workout.dto.SyncChangesDTO;
import com.marvin.workout.dto.SyncRequest;
import com.marvin.workout.dto.SyncResponse;
import com.marvin.workout.dto.SyncResultDTO;
import com.marvin.workout.dto.SyncStatus;
import com.marvin.workout.dto.WorkoutDTO;
import com.marvin.workout.repository.ExerciseRepository;
import com.marvin.workout.repository.PlanRepository;
import com.marvin.workout.repository.RevisionRepository;
import com.marvin.workout.repository.RevisionRepository.RecordType;
import com.marvin.workout.repository.RevisionRepository.RevisionRow;
import com.marvin.workout.repository.SyncRepository;
import com.marvin.workout.repository.WorkoutRepository;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Synchronises the offline data of a client with the database.
 *
 * <p>Writing and reading both happen under the same lock, so a reader never sees a revision while a smaller one is uncommitted.</p>
 */
@Service("workoutSyncService")
public class SyncService {

    private static final Logger LOGGER = LoggerFactory.getLogger(SyncService.class);

    private static final int MAX_ENTRIES = 50;

    private final ExerciseRepository exercises;
    private final PlanRepository plans;
    private final WorkoutRepository workouts;
    private final RevisionRepository revisions;
    private final Validator validator;
    private final TransactionTemplate transaction;

    /**
     * Creates the service.
     *
     * @param exercises          the exercise repository
     * @param plans              the plan repository
     * @param workouts           the workout repository
     * @param revisions          the revision repository
     * @param validator          the validator for incoming records
     * @param transactionManager the transaction manager
     */
    public SyncService(final ExerciseRepository exercises, final PlanRepository plans, final WorkoutRepository workouts,
            final RevisionRepository revisions, final Validator validator, final PlatformTransactionManager transactionManager) {
        this.exercises = exercises;
        this.plans = plans;
        this.workouts = workouts;
        this.revisions = revisions;
        this.validator = validator;
        this.transaction = new TransactionTemplate(transactionManager);
        // Storing each change and reading the next page are transactions of their own, even if a caller already runs in one:
        // a stored change stays committed whatever follows, and the lock is released after each step.
        this.transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /**
     * Stores the changes of a client, each in its own transaction, and returns the records newer than its cursor.
     *
     * @param request the request
     * @return the outcome of each change and the next page of newer records
     * @throws IllegalArgumentException if the request contains more than 50 changes
     */
    public SyncResponse sync(final SyncRequest request) {
        final SyncChangesDTO changes = request.changes();
        requireAllowedSize(changes.exercises().size() + changes.plans().size() + changes.workouts().size());
        final List<SyncResultDTO> results = new ArrayList<>();
        changes.exercises().forEach(dto -> results.add(dto == null ? missingEntry()
                : store(dto, dto.id(), dto.updatedAt(), exercises)));
        changes.plans().forEach(dto -> results.add(dto == null ? missingEntry()
                : store(dto, dto.id(), dto.updatedAt(), plans)));
        changes.workouts().forEach(dto -> results.add(dto == null ? missingEntry()
                : store(dto, dto.id(), dto.updatedAt(), workouts)));
        return transaction.execute(status -> readAfter(request.cursor(), results));
    }

    static void requireAllowedSize(final int changes) {
        if (changes > MAX_ENTRIES) {
            throw new IllegalArgumentException("More than " + MAX_ENTRIES + " changes in one request");
        }
    }

    private static SyncResultDTO missingEntry() {
        return rejected(null, "Eintrag fehlt");
    }

    private static SyncResultDTO rejected(final UUID id, final String reason) {
        LOGGER.warn("Rejected record {}: {}", id, reason);
        return new SyncResultDTO(id, SyncStatus.REJECTED, reason);
    }

    private <T> SyncResultDTO store(final T dto, final UUID id, final Instant updatedAt, final SyncRepository<T> repository) {
        final Set<ConstraintViolation<T>> violations = validator.validate(dto);
        if (!violations.isEmpty()) {
            final String reason = violations.stream()
                    .map(ConstraintViolation::getMessage)
                    .distinct()
                    .sorted()
                    .collect(Collectors.joining("; "));
            return rejected(id, reason);
        }
        try {
            final SyncStatus result = transaction.execute(status -> {
                revisions.lock();
                // The database keeps microseconds only; without truncation a resent record would not compare equal.
                final Instant incoming = updatedAt.truncatedTo(ChronoUnit.MICROS);
                final Optional<Instant> stored = repository.findUpdatedAt(id);
                if (stored.filter(incoming::equals).isPresent()) {
                    return SyncStatus.APPLIED;
                }
                if (stored.filter(incoming::isBefore).isPresent()) {
                    return SyncStatus.STALE;
                }
                repository.upsert(dto, revisions.next());
                return SyncStatus.APPLIED;
            });
            return new SyncResultDTO(id, result, null);
        } catch (final DataAccessException exception) {
            LOGGER.error("Storing record {} failed", id, exception);
            return rejected(id, "Speichern fehlgeschlagen");
        }
    }

    private SyncResponse readAfter(final long cursor, final List<SyncResultDTO> results) {
        revisions.lock();
        final List<RevisionRow> rows = revisions.findAfter(cursor, MAX_ENTRIES + 1);
        final List<RevisionRow> page = rows.subList(0, Math.min(rows.size(), MAX_ENTRIES));
        final List<ExerciseDTO> newerExercises = exercises.findByIds(ids(page, RecordType.EXERCISE));
        final List<PlanDTO> newerPlans = plans.findByIds(ids(page, RecordType.PLAN));
        final List<WorkoutDTO> newerWorkouts = workouts.findByIds(ids(page, RecordType.WORKOUT));
        return new SyncResponse(
                // A cursor above every stored revision means that the database was restored and lost records: the client then resends all.
                page.isEmpty() ? Math.min(cursor, revisions.highest()) : page.get(page.size() - 1).revision(),
                rows.size() > MAX_ENTRIES,
                results,
                new SyncChangesDTO(newerExercises, newerPlans, newerWorkouts));
    }

    private static List<UUID> ids(final List<RevisionRow> rows, final RecordType type) {
        return rows.stream().filter(row -> row.type() == type).map(RevisionRow::id).toList();
    }
}
