package com.marvin.workout.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.marvin.workout.dto.ExerciseDTO;
import com.marvin.workout.dto.PlanDTO;
import com.marvin.workout.dto.SyncChangesDTO;
import com.marvin.workout.dto.SyncRequest;
import com.marvin.workout.dto.SyncResultDTO;
import com.marvin.workout.dto.SyncStatus;
import com.marvin.workout.dto.WorkoutDTO;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Reads the JSON of a synchronisation request entry by entry, so that one unreadable entry does not block the others.
 *
 * <p>Uses its own mapper: whether an entry is accepted must not depend on the mapper configured for the application.</p>
 */
@Component("workoutSyncRequestReader")
public class SyncRequestReader {

    private static final Logger LOGGER = LoggerFactory.getLogger(SyncRequestReader.class);

    // Anything that would be dropped or changed on the way to the database has to fail instead of being reported as saved.
    private static final ObjectMapper MAPPER = JsonMapper.builder()
            .addModule(new JavaTimeModule())
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
            .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
            .build();

    /**
     * Reads a request.
     *
     * @param body the JSON of a {@link SyncRequest}
     * @return the readable entries and the outcomes of the unreadable ones
     * @throws IllegalArgumentException if the request as a whole is unreadable or contains more than 50 changes
     */
    public ParsedSyncRequest read(final byte[] body) {
        final RawChanges changes;
        final long cursor;
        try {
            final RawRequest request = MAPPER.readValue(body, RawRequest.class);
            if (request == null) {
                throw new IllegalArgumentException("Sync request is null");
            }
            cursor = request.cursor();
            changes = Objects.requireNonNullElseGet(request.changes(), () -> new RawChanges(null, null, null));
        } catch (final IOException exception) {
            throw new IllegalArgumentException("Unreadable sync request", exception);
        }
        // Unreadable entries count as well; the service only sees the readable ones.
        SyncService.requireAllowedSize(changes.exercises().size() + changes.plans().size() + changes.workouts().size());

        final SortedMap<Integer, SyncResultDTO> unreadable = new TreeMap<>();
        final int firstPlan = changes.exercises().size();
        final int firstWorkout = firstPlan + changes.plans().size();
        final SyncChangesDTO readable = new SyncChangesDTO(
                convert(changes.exercises(), ExerciseDTO.class, 0, unreadable),
                convert(changes.plans(), PlanDTO.class, firstPlan, unreadable),
                convert(changes.workouts(), WorkoutDTO.class, firstWorkout, unreadable));
        return new ParsedSyncRequest(new SyncRequest(cursor, readable), unreadable);
    }

    private static <T> List<T> convert(final List<JsonNode> entries, final Class<T> type, final int firstPosition,
            final SortedMap<Integer, SyncResultDTO> unreadable) {
        final List<T> readable = new ArrayList<>();
        for (int index = 0; index < entries.size(); index++) {
            final JsonNode entry = entries.get(index);
            try {
                readable.add(MAPPER.treeToValue(entry, type));
            } catch (final JsonProcessingException exception) {
                final SyncResultDTO result = new SyncResultDTO(readId(entry), SyncStatus.REJECTED, "Ungültiges Format");
                LOGGER.warn("Rejected record {}: {}", result.id(), result.reason());
                unreadable.put(firstPosition + index, result);
            }
        }
        return readable;
    }

    // The id is null if it is missing or unreadable, too.
    private static UUID readId(final JsonNode entry) {
        try {
            return MAPPER.treeToValue(entry.get("id"), UUID.class);
        } catch (final JsonProcessingException exception) {
            return null;
        }
    }

    private record RawRequest(long cursor, RawChanges changes) {
    }

    private record RawChanges(List<JsonNode> exercises, List<JsonNode> plans, List<JsonNode> workouts) {

        private RawChanges {
            exercises = Objects.requireNonNullElse(exercises, List.of());
            plans = Objects.requireNonNullElse(plans, List.of());
            workouts = Objects.requireNonNullElse(workouts, List.of());
        }
    }
}
