/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health-demo
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.index.health.demo.r2dbc;

import io.github.mfvanek.pg.index.health.demo.r2dbc.utils.BasePgIndexHealthDemoSpringBootTest;
import io.r2dbc.postgresql.codec.Json;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.ToString;
import lombok.experimental.SuperBuilder;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;

class JsonbTest extends BasePgIndexHealthDemoSpringBootTest {

    @Test
    void readingAndWritingJsonb() {
        final List<Payment> payments = databaseClient.sql("select * from demo.payment order by id limit 10")
            .<Payment>map((row, metadata) -> Payment.builder()
                .paymentId(Objects.requireNonNull(row.get("id", Long.class)))
                .orderId(row.get("order_id", Long.class))
                .status(Objects.requireNonNull(row.get("status", Integer.class)))
                .createdAt(row.get("created_at", OffsetDateTime.class))
                .paymentTotal(row.get("payment_total", BigDecimal.class))
                .info(row.get("info", String.class))
                .build())
            .all()
            .collectList()
            .block();
        assertThat(payments)
            .hasSize(10)
            .flatExtracting(Payment::getInfo)
            .allSatisfy(info -> assertThat(info)
                .isEqualTo("{\" payment\": {\"date\": \"2022-05-27T18:31:42\", \"result\": \"success\"}}"));
        assertThat(payments)
            .allSatisfy(this::checkThatJsonbCanBeSavedToDatabase);
    }

    private void checkThatJsonbCanBeSavedToDatabase(final Payment payment) {
        final String withoutWhitespaces = StringUtils.deleteWhitespace(payment.getInfo());
        assertThat(withoutWhitespaces)
            .isEqualTo("{\"payment\":{\"date\":\"2022-05-27T18:31:42\",\"result\":\"success\"}}");
        final Long count = databaseClient.sql("update demo.payment set info = :info where id = :id")
            .bind("info", Json.of(withoutWhitespaces))
            .bind("id", payment.getPaymentId())
            .fetch()
            .rowsUpdated()
            .block();
        assertThat(count)
            .isEqualTo(1);
    }

    @Getter
    @RequiredArgsConstructor
    @ToString
    @SuperBuilder
    static class Payment {

        private final long paymentId;
        @Nullable
        private final Long orderId;
        private final int status;
        private final OffsetDateTime createdAt;
        private final BigDecimal paymentTotal;
        private final String info;
    }
}
