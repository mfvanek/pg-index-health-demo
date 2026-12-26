/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health-demo
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.index.health.demo.r2dbc.controller;

import io.github.mfvanek.pg.index.health.demo.r2dbc.service.StatisticsCollectorService;
import io.github.mfvanek.pg.index.health.demo.r2dbc.utils.BasePgIndexHealthDemoSpringBootTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;

import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(OutputCaptureExtension.class)
class DbStatisticsControllerTest extends BasePgIndexHealthDemoSpringBootTest {

    @Autowired
    private StatisticsCollectorService statisticsCollectorService;

    @Test
    void getLastResetDateShouldNotReturnNull(final CapturedOutput output) {
        final OffsetDateTime startTestTimestamp = OffsetDateTime.now(clock);
        final OffsetDateTime result = webTestClient.get()
            .uri(uriBuilder -> uriBuilder
                .pathSegment("db", "statistics", "reset")
                .build())
            .accept(MediaType.APPLICATION_JSON)
            .headers(this::setUpBasicAuth)
            .exchange()
            .expectStatus().isOk()
            .expectBody(OffsetDateTime.class)
            .returnResult()
            .getResponseBody();
        assertThat(result)
            .isBefore(startTestTimestamp);
        assertThat(output.getOut())
            .as("waitForStatisticsCollector should not be called")
            .doesNotContain("vacuum analyze");
    }

    @Test
    void doResetWithoutWaitShouldReturnAccepted(final CapturedOutput output) {
        final long startTime = System.nanoTime();
        final OffsetDateTime result = webTestClient.post()
            .uri(uriBuilder -> uriBuilder
                .pathSegment("db", "statistics", "reset")
                .build())
            .contentType(MediaType.APPLICATION_JSON)
            .headers(this::setUpBasicAuth)
            .bodyValue(Boolean.FALSE)
            .exchange()
            .expectStatus().isAccepted()
            .expectBody(OffsetDateTime.class)
            .returnResult()
            .getResponseBody();
        final long executionTime = System.nanoTime() - startTime;
        assertThat(result)
            .isNotNull();
        assertThat(executionTime / 1_000_000L)
            .isLessThan(1_000L); // less than 1000ms
        assertThat(output.getOut())
            .as("waitForStatisticsCollector should not be called")
            .doesNotContain("vacuum analyze");
    }

    @Test
    void doResetWithWaitShouldReturnOk(final CapturedOutput output) {
        final OffsetDateTime offsetDateTime = statisticsCollectorService.resetStatistics().block();
        assertThat(offsetDateTime).isNotNull();

        final long startTime = System.nanoTime();
        final OffsetDateTime result = webTestClient.post()
            .uri(uriBuilder -> uriBuilder
                .pathSegment("db", "statistics", "reset")
                .build())
            .contentType(MediaType.APPLICATION_JSON)
            .headers(this::setUpBasicAuth)
            .bodyValue(Boolean.TRUE)
            .exchange()
            .expectStatus().isOk()
            .expectBody(OffsetDateTime.class)
            .returnResult()
            .getResponseBody();
        final long executionTime = System.nanoTime() - startTime;
        assertThat(result)
            .isNotNull();
        assertThat(executionTime / 1_000_000L)
            .isGreaterThanOrEqualTo(1_000L); // >= 1000ms
        assertThat(output.getOut())
            .as("waitForStatisticsCollector should be called")
            .contains("vacuum analyze");
    }
}
