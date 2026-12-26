/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health-demo
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.index.health.demo.r2dbc.config;

import io.github.mfvanek.pg.connection.HighAvailabilityPgConnection;
import io.github.mfvanek.pg.connection.PrimaryHostDeterminerImpl;
import io.github.mfvanek.pg.connection.factory.ConnectionCredentials;
import io.github.mfvanek.pg.connection.factory.HighAvailabilityPgConnectionFactory;
import io.github.mfvanek.pg.connection.factory.HighAvailabilityPgConnectionFactoryImpl;
import io.github.mfvanek.pg.connection.host.R2dbcPgUrlParser;
import io.github.mfvanek.pg.connection.r2dbc.factory.R2dbcPgConnectionFactory;
import io.github.mfvanek.pg.core.statistics.StatisticsMaintenanceOnHostImpl;
import io.github.mfvanek.pg.health.checks.cluster.StandardChecksOnCluster;
import io.github.mfvanek.pg.health.checks.management.DatabaseManagement;
import io.github.mfvanek.pg.health.checks.management.DatabaseManagementImpl;
import io.github.mfvanek.pg.health.logger.HealthLogger;
import io.github.mfvanek.pg.health.logger.StandardHealthLogger;
import io.github.mfvanek.pg.model.context.PgContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SuppressWarnings("checkstyle:ClassDataAbstractionCoupling")
@Configuration(proxyBeanMethods = false)
public class DatabaseStructureHealthConfig {

    @Bean
    public ConnectionCredentials connectionCredentials(final PostgreSQLContainer postgreSqlContainer) {
        final String r2dbcUrl = R2dbcPgUrlParser.URL_HEADER + postgreSqlContainer.getHost() + ":" + postgreSqlContainer.getFirstMappedPort() +
            "/" + postgreSqlContainer.getDatabaseName();
        return ConnectionCredentials.ofUrl(r2dbcUrl, postgreSqlContainer.getUsername(), postgreSqlContainer.getPassword());
    }

    @Bean
    public HighAvailabilityPgConnectionFactory highAvailabilityPgConnectionFactory() {
        return new HighAvailabilityPgConnectionFactoryImpl(new R2dbcPgConnectionFactory(), new PrimaryHostDeterminerImpl());
    }

    @Bean
    public HealthLogger healthLogger(final ConnectionCredentials connectionCredentials,
                                     final HighAvailabilityPgConnectionFactory highAvailabilityPgConnectionFactory) {
        return new StandardHealthLogger(connectionCredentials, highAvailabilityPgConnectionFactory, new StandardChecksOnCluster());
    }

    @Bean(destroyMethod = "close")
    public HighAvailabilityPgConnection highAvailabilityPgConnection(
        final ConnectionCredentials connectionCredentials,
        final HighAvailabilityPgConnectionFactory highAvailabilityPgConnectionFactory) {
        return highAvailabilityPgConnectionFactory.of(connectionCredentials);
    }

    @Bean
    public DatabaseManagement databaseManagement(final HighAvailabilityPgConnection highAvailabilityPgConnection) {
        return new DatabaseManagementImpl(highAvailabilityPgConnection, StatisticsMaintenanceOnHostImpl::new);
    }

    @Bean
    public PgContext pgContext() {
        return PgContext.of("demo");
    }
}
