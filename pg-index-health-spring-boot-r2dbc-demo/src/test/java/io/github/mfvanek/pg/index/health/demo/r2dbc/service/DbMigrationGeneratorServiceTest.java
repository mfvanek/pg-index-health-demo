/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health-demo
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.index.health.demo.r2dbc.service;

import io.github.mfvanek.pg.generator.DbMigrationGenerator;
import io.github.mfvanek.pg.health.checks.common.DatabaseCheckOnCluster;
import io.github.mfvanek.pg.index.health.demo.r2dbc.utils.BasePgIndexHealthDemoSpringBootTest;
import io.github.mfvanek.pg.model.constraint.ForeignKey;
import io.github.mfvanek.pg.model.context.PgContext;
import io.r2dbc.spi.Connection;
import io.r2dbc.spi.ConnectionFactory;
import io.r2dbc.spi.Statement;
import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.r2dbc.core.binding.BindMarkersFactory;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import reactor.core.Disposable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(OutputCaptureExtension.class)
class DbMigrationGeneratorServiceTest extends BasePgIndexHealthDemoSpringBootTest {

    @Autowired
    DbMigrationGeneratorService dbMigrationGeneratorService;

    @MockitoBean
    DbMigrationGenerator<@NonNull ForeignKey> dbMigrationGenerator;

    @Autowired
    private DatabaseCheckOnCluster<@NonNull ForeignKey> foreignKeysNotCoveredWithIndex;

    @Autowired
    private PgContext pgContext;

    @Test
    void throwsIllegalStateExceptionWhenEmptyMigrationString(final CapturedOutput output) {
        final List<ForeignKey> foreignKeys = dbMigrationGeneratorService.getForeignKeysFromDb().block();
        when(dbMigrationGenerator.generate(foreignKeys)).thenReturn(List.of());

        assertThatThrownBy(this::generateMigrations)
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("There should be no foreign keys not covered by the index");
        assertThat(output).contains("Generated migrations: []");
    }

    @Test
    void logsAboutSqlExceptionWhenBadMigrationStringAndThrowsExceptionAfter(final CapturedOutput output) {
        final List<ForeignKey> foreignKeys = dbMigrationGeneratorService.getForeignKeysFromDb().block();
        when(dbMigrationGenerator.generate(foreignKeys)).thenReturn(List.of("select * from payments"));

        assertThatThrownBy(this::generateMigrations)
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("There should be no foreign keys not covered by the index");
        assertThat(output).contains("Error running migration");
    }

    @Test
    void statementTimeoutShouldBeTurnedOffOnlyForMigrations(final CapturedOutput output) {
        final List<ForeignKey> foreignKeys = dbMigrationGeneratorService.getForeignKeysFromDb().block();
        when(dbMigrationGenerator.generate(foreignKeys)).thenReturn(List.of("select pg_sleep(1.1)"));

        assertThatThrownBy(this::generateMigrations)
            .isInstanceOf(IllegalStateException.class);
        assertThat(output).doesNotContain("Error running migration");

        // Parallel queries occupy all connections of the pool
        final List<String> timeouts = Flux.range(0, 10)
            .flatMap(i -> databaseClient.sql("select current_setting('statement_timeout') from pg_sleep(0.3)")
                .mapValue(String.class)
                .one())
            .collectList()
            .block();
        assertThat(timeouts)
            .hasSize(10)
            .containsOnly("1s");
    }

    @Test
    void brokenConnectionShouldNotHideMigrationError(final CapturedOutput output) {
        final List<ForeignKey> foreignKeys = dbMigrationGeneratorService.getForeignKeysFromDb().block();
        when(dbMigrationGenerator.generate(foreignKeys)).thenReturn(List.of("select pg_terminate_backend(pg_backend_pid())"));

        assertThatThrownBy(this::generateMigrations)
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("There should be no foreign keys not covered by the index");
        assertThat(output)
            .contains("Error running migration")
            .contains("Could not reset statement timeout");
    }

    @Test
    void statementTimeoutShouldBeResetWhenRequestIsCancelledWhileTurningItOff() {
        final Connection connection = mock(Connection.class);
        final Statement neverEnding = mock(Statement.class);
        when(neverEnding.execute()).thenAnswer(i -> Mono.never());
        when(connection.createStatement(anyString())).thenReturn(neverEnding);
        when(connection.close()).thenAnswer(i -> Mono.empty());
        final ConnectionFactory connectionFactory = mock(ConnectionFactory.class);
        when(connectionFactory.create()).thenAnswer(i -> Mono.just(connection));
        final DatabaseClient client = DatabaseClient.builder()
            .connectionFactory(connectionFactory)
            .bindMarkers(BindMarkersFactory.anonymous("?"))
            .build();
        final DbMigrationGeneratorService service = new DbMigrationGeneratorService(
            client, dbMigrationGenerator, foreignKeysNotCoveredWithIndex, pgContext);

        final Disposable request = service.generateMigrationsWithForeignKeysChecked().subscribe();
        verify(neverEnding, timeout(5_000L)).execute();
        verify(connection).createStatement("set statement_timeout = 0");
        request.dispose();

        verify(connection).createStatement("reset statement_timeout");
        verify(neverEnding, times(2)).execute();
    }

    private void generateMigrations() {
        dbMigrationGeneratorService.generateMigrationsWithForeignKeysChecked().block();
    }
}
