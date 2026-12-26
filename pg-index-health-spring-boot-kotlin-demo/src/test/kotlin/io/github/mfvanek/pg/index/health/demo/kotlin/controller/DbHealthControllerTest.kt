/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health-demo
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.index.health.demo.kotlin.controller

import io.github.mfvanek.pg.index.health.demo.kotlin.dto.DatabaseHealthResponse
import io.github.mfvanek.pg.index.health.demo.kotlin.utils.BasePgIndexHealthDemoSpringBootTest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType

class DbHealthControllerTest : BasePgIndexHealthDemoSpringBootTest() {

    @Test
    fun shouldCollectHealthData() {
        webTestClient.get()
            .uri("/db/health")
            .accept(MediaType.APPLICATION_JSON)
            .headers(this::setUpBasicAuth)
            .exchange()
            .expectStatus().isOk
            .expectBody(DatabaseHealthResponse::class.java)
            .consumeWith { response ->
                val healthResponse = response.responseBody
                assertThat(healthResponse).isNotNull()
                assertThat(healthResponse!!.healthData).isNotEmpty()
                // TODO poor test, need to check the actual result
            }
    }

    @Test
    fun preflightRequestShouldNotRequireAuthorization() {
        webTestClient.options()
            .uri("/db/health")
            .header(HttpHeaders.ORIGIN, "http://localhost:8090")
            .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
            .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization")
            .exchange()
            .expectStatus().isOk
            .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "*")
            .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS, "authorization")
    }

    @Test
    fun crossOriginRequestShouldStillRequireAuthorization() {
        webTestClient.get()
            .uri("/db/health")
            .header(HttpHeaders.ORIGIN, "http://localhost:8090")
            .exchange()
            .expectStatus().isUnauthorized
            .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "*")
    }
}
