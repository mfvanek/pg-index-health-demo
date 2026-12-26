/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health-demo
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.index.health.demo.r2dbc;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class PgIndexHealthSpringBootR2dbcDemoApplication {

    public static void main(final String[] args) {
        SpringApplication.run(PgIndexHealthSpringBootR2dbcDemoApplication.class, args);
    }
}
