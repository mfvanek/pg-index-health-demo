/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health-demo
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.index.health.demo.r2dbc.controller;

import io.github.mfvanek.pg.index.health.demo.r2dbc.dto.MigrationError;
import io.github.mfvanek.pg.index.health.demo.r2dbc.service.DbMigrationGeneratorService;
import io.github.mfvanek.pg.index.health.demo.r2dbc.utils.BasePgIndexHealthDemoSpringBootTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import reactor.core.publisher.Mono;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

class DbMigrationControllerMockTest extends BasePgIndexHealthDemoSpringBootTest {

    @MockitoBean
    DbMigrationGeneratorService dbMigrationGeneratorService;

    @Test
    void returnsMigrationErrorWhenKeysAfterAreNotEmpty() {
        final IllegalStateException illegalStateException = new IllegalStateException("There should be no foreign keys not covered by the index");
        when(dbMigrationGeneratorService.generateMigrationsWithForeignKeysChecked())
            .thenReturn(Mono.error(illegalStateException));

        final MigrationError result = webTestClient
            .post()
            .uri(uriBuilder -> uriBuilder
                .pathSegment("db", "migration", "generate")
                .build())
            .accept(MediaType.APPLICATION_JSON)
            .headers(this::setUpBasicAuth)
            .exchange()
            .expectStatus().isEqualTo(HttpStatus.EXPECTATION_FAILED)
            .expectBody(MigrationError.class)
            .returnResult()
            .getResponseBody();

        assertThat(result)
            .isNotNull()
            .isInstanceOf(MigrationError.class);
        assertThat(result.message()).contains("Migrations failed: There should be no foreign keys not covered by the index");
    }
}
