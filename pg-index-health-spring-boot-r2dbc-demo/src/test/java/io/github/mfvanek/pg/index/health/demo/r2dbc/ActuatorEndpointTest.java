/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health-demo
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.index.health.demo.r2dbc;

import io.github.mfvanek.pg.index.health.demo.r2dbc.utils.BasePgIndexHealthDemoSpringBootTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;

import static org.assertj.core.api.Assertions.assertThat;

class ActuatorEndpointTest extends BasePgIndexHealthDemoSpringBootTest {

    private WebTestClient actuatorClient;

    @BeforeEach
    void setUp() {
        this.actuatorClient = WebTestClient.bindToServer()
            .baseUrl("http://localhost:" + actuatorPort + "/actuator/")
            .defaultHeaders(super::setUpBasicAuth)
            .build();
    }

    @Test
    void actuatorShouldBeRunOnSeparatePort() {
        assertThat(actuatorPort)
            .isNotEqualTo(port);
    }

    @Test
    void actuatorShouldRequireAuthorization() {
        final HttpStatusCode status = WebTestClient.bindToServer()
            .baseUrl("http://localhost:" + actuatorPort + "/actuator/")
            .build()
            .get()
            .uri("health")
            .exchange()
            .returnResult(Void.class)
            .getStatus();
        assertThat(status)
            .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @ParameterizedTest
    @CsvSource(value = {
        "prometheus|jvm_threads_live_threads|text/plain",
        "health|{\"groups\":[\"liveness\",\"readiness\"],\"status\":\"UP\"}|application/json",
        "health/liveness|{\"status\":\"UP\"}|application/json",
        "health/readiness|{\"status\":\"UP\"}|application/json",
        "liquibase|{\"contexts\":{\"pg-index-health-spring-boot-r2dbc-demo\":{\"liquibaseBeans\":{\"liquibase\":{\"changeSets\"|application/json",
        "info|\"version\":|application/json"}, delimiter = '|')
    void actuatorEndpointShouldReturnOk(final String endpointName,
                                        final String expectedSubstring,
                                        final String mediaType) {
        final String result = actuatorClient.get()
            .uri(uriBuilder -> uriBuilder
                .path(endpointName)
                .build())
            .accept(MediaType.valueOf(mediaType))
            .exchange()
            .expectStatus().isOk()
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();
        assertThat(result)
            .contains(expectedSubstring);
    }

    @Test
    void swaggerUiEndpointShouldReturnFound() {
        final byte[] result = actuatorClient.get()
            .uri(uriBuilder -> uriBuilder
                .pathSegment("swagger-ui")
                .build())
            .accept(MediaType.TEXT_HTML)
            .exchange()
            .expectStatus().isFound()
            .expectHeader().location("/actuator/swagger-ui/index.html")
            .expectBody()
            .returnResult()
            .getResponseBody();
        assertThat(result).isNull();
    }

    @Test
    void readinessProbeShouldBeCollectedFromApplicationMainPort() {
        final String result = webTestClient.get()
            .uri(uriBuilder -> uriBuilder
                .pathSegment("readyz")
                .build())
            .accept(MediaType.APPLICATION_JSON)
            .headers(this::setUpBasicAuth)
            .exchange()
            .expectStatus().isOk()
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();
        assertThat(result)
            .isEqualTo("{\"status\":\"UP\"}");

        final String metricsResult = actuatorClient.get()
            .uri(uriBuilder -> uriBuilder
                .path("prometheus")
                .build())
            .accept(MediaType.valueOf("text/plain"))
            .exchange()
            .expectStatus().isOk()
            .expectBody(String.class)
            .returnResult()
            .getResponseBody();
        assertThat(metricsResult)
            .contains("http_server_requests_seconds_bucket");
    }
}
