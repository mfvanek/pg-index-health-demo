/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health-demo
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.index.health.demo.without.spring.utils;

import io.github.mfvanek.pg.connection.HighAvailabilityPgConnection;
import io.github.mfvanek.pg.connection.HighAvailabilityPgConnectionImpl;
import io.github.mfvanek.pg.connection.PgConnection;
import io.github.mfvanek.pg.connection.host.PgHostImpl;
import io.github.mfvanek.pg.connection.jdbc.JdbcPgConnection;
import io.github.mfvanek.pg.core.statistics.StatisticsMaintenanceOnHostImpl;
import io.github.mfvanek.pg.core.utils.ClockHolder;
import io.github.mfvanek.pg.health.checks.management.DatabaseManagement;
import io.github.mfvanek.pg.health.checks.management.DatabaseManagementImpl;
import lombok.SneakyThrows;
import lombok.experimental.UtilityClass;
import lombok.extern.slf4j.Slf4j;

import java.sql.Connection;
import java.sql.Statement;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.util.Optional;
import javax.sql.DataSource;

@Slf4j
@UtilityClass
public final class StatisticsCollector {

    public static ZonedDateTime resetStatistics(final DataSource dataSource,
                                                final String databaseUrl) {
        final PgConnection pgConnection = JdbcPgConnection.of(dataSource, PgHostImpl.ofUrl(databaseUrl));
        try (HighAvailabilityPgConnection haPgConnection = HighAvailabilityPgConnectionImpl.of(pgConnection)) {
            final DatabaseManagement databaseManagement = new DatabaseManagementImpl(haPgConnection, StatisticsMaintenanceOnHostImpl::new);
            databaseManagement.resetStatistics();
            waitForStatisticsCollector(dataSource);
            final Optional<OffsetDateTime> resetTimestamp = databaseManagement.getLastStatsResetTimestamp();
            final ZonedDateTime zonedDateTime = resetTimestamp
                .orElseThrow(IllegalStateException::new)
                .atZoneSameInstant(ClockHolder.clock().getZone());
            log.info("Last statistics reset was at {}", zonedDateTime);
            return zonedDateTime;
        }
    }

    @SneakyThrows
    static void waitForStatisticsCollector(final DataSource dataSource) {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            log.info("Waiting for statistics collector via executing 'vacuum analyze' command");
            statement.execute("vacuum analyze;");
            Thread.sleep(1000L);
        }
    }
}
