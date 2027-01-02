package com.marvin.workout.controller;

import com.marvin.workout.dto.SyncRequest;
import com.marvin.workout.dto.SyncResponse;
import com.marvin.workout.service.SyncService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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

    private final SyncService service;

    /**
     * Creates the controller.
     *
     * @param service the sync service
     */
    public SyncController(final SyncService service) {
        this.service = service;
    }

    /**
     * Stores the changes of the client and returns the records newer than its cursor.
     *
     * @param request the cursor and the changes
     * @return the outcome of each change and the next page of newer records
     */
    @PostMapping("/sync")
    @Operation(summary = "Synchronise exercises, plans and workouts")
    public Mono<SyncResponse> sync(@RequestBody final SyncRequest request) {
        return Mono.fromCallable(() -> service.sync(request))
                .subscribeOn(Schedulers.boundedElastic());
    }
}
