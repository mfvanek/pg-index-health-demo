/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health-demo
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.index.health.demo.r2dbc.service;

import io.github.mfvanek.pg.generator.DbMigrationGenerator;
import io.github.mfvanek.pg.index.health.demo.r2dbc.utils.BasePgIndexHealthDemoSpringBootTest;
import io.github.mfvanek.pg.model.constraint.ForeignKey;
import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import reactor.core.publisher.Flux;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(OutputCaptureExtension.class)
class DbMigrationGeneratorServiceTest extends BasePgIndexHealthDemoSpringBootTest {

    @Autowired
    DbMigrationGeneratorService dbMigrationGeneratorService;

    @MockitoBean
    DbMigrationGenerator<@NonNull ForeignKey> dbMigrationGenerator;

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

    private void generateMigrations() {
        dbMigrationGeneratorService.generateMigrationsWithForeignKeysChecked().block();
    }
}
