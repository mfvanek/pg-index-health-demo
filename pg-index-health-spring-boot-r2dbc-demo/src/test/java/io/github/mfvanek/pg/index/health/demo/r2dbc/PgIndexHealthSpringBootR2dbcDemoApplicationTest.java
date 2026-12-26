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
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.dao.DataAccessException;
import org.springframework.web.cors.reactive.CorsConfigurationSource;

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

    private void executeQuery(final String sql) {
        databaseClient.sql(sql).then().block();
    }
}
