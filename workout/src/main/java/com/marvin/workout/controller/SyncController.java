package com.marvin.workout.controller;

import com.marvin.workout.dto.SyncRequest;
import com.marvin.workout.dto.SyncResponse;
import com.marvin.workout.service.ParsedSyncRequest;
import com.marvin.workout.service.SyncRequestReader;
import com.marvin.workout.service.SyncService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/** REST endpoint synchronising the offline data of the client. */
@RestController("workoutSyncController")
@RequestMapping("/workout")
@Tag(name = "Workout")
public class SyncController {

    private final SyncRequestReader reader;
    private final SyncService service;

    /**
     * Creates the controller.
     *
     * @param reader  the reader for the request body
     * @param service the sync service
     */
    public SyncController(final SyncRequestReader reader, final SyncService service) {
        this.reader = reader;
        this.service = service;
    }

    /**
     * Stores the changes of the client and returns the records newer than its cursor.
     *
     * <p>Takes the raw body because a single unreadable record must be rejected on its own instead of failing the request.</p>
     *
     * @param body the JSON with the cursor and the changes
     * @return the outcome of each change and the next page of newer records
     */
    @PostMapping(path = "/sync", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Synchronise exercises, plans and workouts",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    content = @Content(schema = @Schema(implementation = SyncRequest.class))))
    public Mono<SyncResponse> sync(@RequestBody final byte[] body) {
        return Mono.fromCallable(() -> {
            final ParsedSyncRequest request = reader.read(body);
            return request.complete(service.sync(request.readable()));
        }).subscribeOn(Schedulers.boundedElastic());
    }
}
