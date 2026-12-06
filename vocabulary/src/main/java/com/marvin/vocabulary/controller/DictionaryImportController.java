package com.marvin.vocabulary.controller;

import com.marvin.vocabulary.dictionaryimport.DictionaryImportService;
import com.marvin.vocabulary.dictionaryimport.DictionaryImportStatus;
import com.marvin.vocabulary.dictionaryimport.StartResult;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

@RestController
@RequestMapping("/vocabulary/dictionary/import")
@RequiredArgsConstructor
public class DictionaryImportController {

    private final DictionaryImportService service;

    @PostMapping
    public Mono<ResponseEntity<DictionaryImportStatus>> start(@RequestParam(defaultValue = "false") final boolean force) {
        return Mono.fromCallable(() -> service.start(force))
                .subscribeOn(Schedulers.boundedElastic())
                .map(result -> ResponseEntity.status(result == StartResult.STARTED ? HttpStatus.ACCEPTED : HttpStatus.CONFLICT)
                        .body(service.status()));
    }

    @GetMapping
    public Mono<DictionaryImportStatus> status() {
        return Mono.fromSupplier(service::status);
    }
}
