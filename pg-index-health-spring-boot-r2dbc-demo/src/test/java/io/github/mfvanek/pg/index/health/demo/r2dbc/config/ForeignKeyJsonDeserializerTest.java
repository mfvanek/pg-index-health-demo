/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health-demo
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.index.health.demo.r2dbc.config;

import io.github.mfvanek.pg.index.health.demo.r2dbc.utils.BasePgIndexHealthDemoSpringBootTest;
import io.github.mfvanek.pg.model.constraint.ForeignKey;
import io.github.mfvanek.pg.model.context.PgContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JacksonModule;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ForeignKeyJsonDeserializerTest extends BasePgIndexHealthDemoSpringBootTest {

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void deserializeShouldWork() {
        assertThat(objectMapper.registeredModules())
            .extracting(JacksonModule::getModuleName)
            .contains("PgIndexHealthModelModule");

        final ForeignKey original = ForeignKey.ofBigint(PgContext.ofDefault(), "users", "fk_user_role", "role_id");
        final String json = objectMapper.writeValueAsString(original);
        assertThat(json)
            .isEqualTo("""
                {"constraint":{"tableName":"users","constraintName":"fk_user_role","constraintType":"FOREIGN_KEY"},\
                "columns":[{"tableName":"users","columnName":"role_id","notNull":true,"columnType":"bigint"}]}""");
        final ForeignKey restored = objectMapper.readValue(json, ForeignKey.class);
        assertThat(restored)
            .isEqualTo(original);
    }

    @Test
    void deserializeShouldThrowExceptionWhenNoColumns() {
        final String json = """
            {"columns":[{"tableName":"users","columnName":"role_id","notNull":true,"columnType":"bigint"}]}""";

        assertThatThrownBy(() -> objectMapper.readValue(json, ForeignKey.class))
            .isInstanceOf(JacksonException.class)
            .hasMessageStartingWith("Missing required field: constraint");
    }

    @Test
    void deserializeShouldThrowExceptionWhenColumnsIsNotArray() {
        final String json = """
            {"constraint":{"tableName":"users","constraintName":"fk_user_role","constraintType":"FOREIGN_KEY"},\
            "columns":[]}""";

        assertThatThrownBy(() -> objectMapper.readValue(json, ForeignKey.class))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("columns cannot be empty");
    }
}
