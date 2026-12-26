/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health-demo
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.index.health.demo.r2dbc.config;

import io.r2dbc.spi.ConnectionFactoryOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.r2dbc.autoconfigure.ConnectionFactoryOptionsBuilderCustomizer;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.time.Duration;

@Configuration(proxyBeanMethods = false)
public class DatabaseConfig {

    /**
     * Spring Boot connects both R2DBC (the application) and JDBC (only Liquibase migrations) to this container.
     */
    @Bean(initMethod = "start", destroyMethod = "stop")
    @ServiceConnection
    public PostgreSQLContainer postgreSqlContainer() {
        return new PostgreSQLContainer("postgres:19.0")
            .withDatabaseName("demo_for_pg_index_health")
            .withUsername("demo_user")
            .withPassword("myUniquePassword");
    }

    /**
     * The analogue of {@code spring.jdbc.template.query-timeout}: Spring Boot has no such property for R2DBC.
     */
    @Bean
    public ConnectionFactoryOptionsBuilderCustomizer statementTimeoutCustomizer(
        @Value("${pgih.r2dbc.app.statement-timeout}") final Duration statementTimeout) {
        return builder -> builder.option(ConnectionFactoryOptions.STATEMENT_TIMEOUT, statementTimeout);
    }
}
