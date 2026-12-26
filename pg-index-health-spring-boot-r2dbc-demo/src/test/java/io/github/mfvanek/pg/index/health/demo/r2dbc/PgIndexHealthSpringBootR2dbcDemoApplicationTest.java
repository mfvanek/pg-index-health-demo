/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health-demo
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.index.health.demo.r2dbc;

import io.github.mfvanek.pg.connection.HighAvailabilityPgConnection;
import io.github.mfvanek.pg.index.health.demo.r2dbc.utils.BasePgIndexHealthDemoSpringBootTest;
import io.r2dbc.pool.ConnectionPool;
import io.r2dbc.spi.Connection;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.cors.reactive.CorsConfigurationSource;
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PgIndexHealthSpringBootR2dbcDemoApplicationTest extends BasePgIndexHealthDemoSpringBootTest {

    @Autowired
    private ApplicationContext context;

    @Test
    void contextLoads() {
        assertThat(context.getBean("connectionFactory"))
            .isInstanceOf(ConnectionPool.class);
        assertThat(context.getBean("highAvailabilityPgConnection", HighAvailabilityPgConnection.class)
            .getConnectionToPrimary().getHost().getPgUrl())
            .startsWith("r2dbc:postgresql://");
        assertThat(context.getBean("corsConfigurationSource"))
            .isInstanceOf(CorsConfigurationSource.class);
    }

    @Test
    @DisplayName("JDBC is used only by Liquibase")
    void contextShouldNotContainDataSource() {
        assertThat(context.getBeanNamesForType(DataSource.class))
            .isEmpty();
    }

    @Test
    @DisplayName("Throws exception when query exceeds timeout")
    void exceptionWithLongQuery() {
        assertThatThrownBy(() -> executeQuery("select pg_sleep(1.1);"))
            .isInstanceOf(DataAccessException.class)
            .hasStackTraceContaining("canceling statement due to statement timeout");
    }

    @Test
    @DisplayName("Does not throw exception when query does not exceed timeout")
    void exceptionNotThrownWithNotLongQuery() {
        assertThatNoException().isThrownBy(() -> executeQuery("select pg_sleep(0.9);"));
    }

    @Test
    @DisplayName("Requests fail instead of waiting forever when all connections are busy")
    void exhaustedPoolShouldNotHangRequests() {
        final ConnectionPool pool = context.getBean(ConnectionPool.class);
        final List<Connection> connections = Flux.range(0, 10)
            .flatMap(i -> pool.create())
            .collectList()
            .block();
        try {
            final HttpStatusCode status = webTestClient.mutate()
                .responseTimeout(Duration.ofSeconds(15L))
                .build()
                .get()
                .uri("/readyz")
                .headers(this::setUpBasicAuth)
                .exchange()
                .returnResult(String.class)
                .getStatus();
            assertThat(status)
                .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        } finally {
            Flux.fromIterable(Objects.requireNonNull(connections))
                .flatMap(Connection::close)
                .blockLast();
        }
    }

    private void executeQuery(final String sql) {
        databaseClient.sql(sql).then().block();
    }
}
