/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health-demo
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.index.health.demo.r2dbc.service;

import io.github.mfvanek.pg.generator.DbMigrationGenerator;
import io.github.mfvanek.pg.health.checks.common.DatabaseCheckOnCluster;
import io.github.mfvanek.pg.index.health.demo.r2dbc.dto.ForeignKeyMigrationResponse;
import io.github.mfvanek.pg.model.constraint.ForeignKey;
import io.github.mfvanek.pg.model.context.PgContext;
import io.r2dbc.spi.Connection;
import io.r2dbc.spi.Result;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.List;

@Slf4j
@RequiredArgsConstructor
@Service
public class DbMigrationGeneratorService {

    private final DatabaseClient databaseClient;
    private final DbMigrationGenerator<ForeignKey> dbMigrationGenerator;
    private final DatabaseCheckOnCluster<ForeignKey> foreignKeysNotCoveredWithIndex;
    private final PgContext pgContext;

    public Mono<ForeignKeyMigrationResponse> generateMigrationsWithForeignKeysChecked() {
        return getForeignKeysFromDb()
            .flatMap(keysBefore -> {
                final List<String> migrations = generateMigrations(keysBefore);
                return runGeneratedMigrations(migrations)
                    .then(getForeignKeysFromDb())
                    .map(keysAfter -> buildResponse(keysBefore, keysAfter, migrations));
            });
    }

    Mono<List<ForeignKey>> getForeignKeysFromDb() {
        // Checks are blocking calls and must not be executed on an event loop thread
        return Mono.fromCallable(() -> foreignKeysNotCoveredWithIndex.check(pgContext))
            .subscribeOn(Schedulers.boundedElastic());
    }

    private static ForeignKeyMigrationResponse buildResponse(final List<ForeignKey> keysBefore,
                                                             final List<ForeignKey> keysAfter,
                                                             final List<String> migrations) {
        if (!keysAfter.isEmpty()) {
            throw new IllegalStateException("There should be no foreign keys not covered by the index");
        }
        return new ForeignKeyMigrationResponse(keysBefore, keysAfter, migrations);
    }

    private List<String> generateMigrations(final List<ForeignKey> foreignKeys) {
        final List<String> generatedMigrations = dbMigrationGenerator.generate(foreignKeys);
        log.info("Generated migrations: {}", generatedMigrations);
        return generatedMigrations;
    }

    private Mono<Void> runGeneratedMigrations(final List<String> generatedMigrations) {
        // An interrupted "create index concurrently" leaves an invalid index, so the statement timeout is turned off.
        // It is done inside the closure: the timeout must be reset even if the request is cancelled at that moment
        return databaseClient.inConnection(connection -> Mono.usingWhen(
                Mono.just(connection),
                c -> Flux.fromIterable(generatedMigrations)
                    .startWith("set statement_timeout = 0")
                    .concatMap(sql -> execute(c, sql))
                    .then(),
                DbMigrationGeneratorService::resetStatementTimeout))
            .doOnError(DataAccessException.class, e -> log.error("Error running migration", e))
            .onErrorComplete(DataAccessException.class);
    }

    private static Mono<Void> resetStatementTimeout(final Connection connection) {
        // An error here means that the connection is broken. It must not replace the original error of the migration
        return execute(connection, "reset statement_timeout")
            .doOnError(e -> log.warn("Could not reset statement timeout", e))
            .onErrorComplete();
    }

    private static Mono<Void> execute(final Connection connection, final String sql) {
        return Flux.from(connection.createStatement(sql).execute())
            .concatMap(Result::getRowsUpdated)
            .then();
    }
}
