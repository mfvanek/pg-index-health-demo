/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health-demo
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.index.health.demo.r2dbc.controller;

import io.github.mfvanek.pg.index.health.demo.r2dbc.service.StatisticsCollectorService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.time.OffsetDateTime;

@RequiredArgsConstructor
@RestController
@RequestMapping("/db/statistics")
public class DbStatisticsController {

    private final StatisticsCollectorService statisticsCollectorService;

    @GetMapping("/reset")
    public Mono<OffsetDateTime> getLastResetDate() {
        return statisticsCollectorService.getLastStatsResetTimestamp();
    }

    @PostMapping("/reset")
    public Mono<ResponseEntity<OffsetDateTime>> doReset(@RequestBody final boolean wait) {
        if (wait) {
            return statisticsCollectorService.resetStatistics()
                .map(ResponseEntity::ok);
        }

        return statisticsCollectorService.resetStatisticsNoWait()
            .then(statisticsCollectorService.getLastStatsResetTimestamp())
            .map(timestamp -> ResponseEntity.accepted().body(timestamp));
    }
}
