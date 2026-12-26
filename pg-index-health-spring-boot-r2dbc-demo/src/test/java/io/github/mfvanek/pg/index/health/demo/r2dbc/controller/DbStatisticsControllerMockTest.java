/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health-demo
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.index.health.demo.r2dbc.controller;

import io.github.mfvanek.pg.health.checks.management.DatabaseManagement;
import io.github.mfvanek.pg.index.health.demo.r2dbc.service.StatisticsCollectorService;
import io.github.mfvanek.pg.index.health.demo.r2dbc.utils.BasePgIndexHealthDemoSpringBootTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

class DbStatisticsControllerMockTest extends BasePgIndexHealthDemoSpringBootTest {

    @MockitoBean
    private DatabaseManagement databaseManagement;

    @Autowired
    private StatisticsCollectorService statisticsCollectorService;

    @Test
    void shouldExplainWhyResetStatisticsFailed() {
        when(databaseManagement.resetStatistics())
            .thenReturn(Boolean.FALSE);

        assertThatThrownBy(() -> statisticsCollectorService.resetStatistics().block())
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("Could not reset statistics");
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void shouldReturnErrorWhenResetStatisticsUnsuccessful(final boolean wait) {
        when(databaseManagement.resetStatistics())
            .thenReturn(Boolean.FALSE);
        final Object result = webTestClient.post()
            .uri(uriBuilder -> uriBuilder
                .pathSegment("db", "statistics", "reset")
                .build())
            .contentType(MediaType.APPLICATION_JSON)
            .headers(this::setUpBasicAuth)
            .bodyValue(wait)
            .exchange()
            .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
            .expectBody(Object.class)
            .returnResult()
            .getResponseBody();
        assertThat(result)
            .isNotNull()
            .satisfies(b -> assertThat(b.toString()).contains("Internal Server Error"));
    }
}
