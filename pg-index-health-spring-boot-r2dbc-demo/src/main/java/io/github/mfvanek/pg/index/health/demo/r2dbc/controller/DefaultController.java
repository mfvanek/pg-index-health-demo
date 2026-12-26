/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health-demo
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.index.health.demo.r2dbc.controller;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;

@Slf4j
@RestController
public class DefaultController {

    @Value("${server.port}")
    private int port;

    @Value("${management.server.port}")
    private int actuatorPort;

    @GetMapping("/")
    public ResponseEntity<Void> redirect(final ServerHttpRequest request) {
        final String requestUrl = UriComponentsBuilder.fromUri(request.getURI()).replaceQuery(null).toUriString();
        final String targetUrl = requestUrl.replace(String.valueOf(port), String.valueOf(actuatorPort)) + "actuator/swagger-ui";
        log.info("Redirecting to {}", targetUrl);
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(targetUrl)).build();
    }
}
