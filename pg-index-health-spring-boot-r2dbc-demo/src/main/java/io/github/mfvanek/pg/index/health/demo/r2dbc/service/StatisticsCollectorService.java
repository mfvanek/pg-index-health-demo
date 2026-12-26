/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health-demo
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.index.health.demo.r2dbc.service;

import io.github.mfvanek.pg.health.checks.management.DatabaseManagement;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;
import java.time.OffsetDateTime;

@Slf4j
@RequiredArgsConstructor
@Service
public class StatisticsCollectorService {

    private static final Duration STATISTICS_COLLECTOR_DELAY = Duration.ofSeconds(1L);

    private final DatabaseClient databaseClient;
    private final DatabaseManagement databaseManagement;

    public Mono<OffsetDateTime> getLastStatsResetTimestamp() {
        return Mono.fromCallable(() -> databaseManagement.getLastStatsResetTimestamp().orElse(OffsetDateTime.MIN))
            .subscribeOn(Schedulers.boundedElastic())
            .doOnNext(result -> log.trace("Last stats reset timestamp = {}", result));
    }

    /**
     * Fails with {@link IllegalStateException} if statistics could not be reset.
     */
    public Mono<Void> resetStatisticsNoWait() {
        return Mono.fromCallable(databaseManagement::resetStatistics)
            .subscribeOn(Schedulers.boundedElastic())
            .filter(Boolean::booleanValue)
            .switchIfEmpty(Mono.error(() -> new IllegalStateException("Could not reset statistics")))
            .then();
    }

    public Mono<OffsetDateTime> resetStatistics() {
        return resetStatisticsNoWait()
            .then(waitForStatisticsCollector())
            .then(getLastStatsResetTimestamp());
    }

    private Mono<Void> waitForStatisticsCollector() {
        return databaseClient.sql("vacuum analyze;")
            .then()
            .then(Mono.delay(STATISTICS_COLLECTOR_DELAY))
            .then();
    }
}
