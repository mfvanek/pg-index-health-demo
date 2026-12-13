/*
 * Copyright (c) 2019-2026. Ivan Vakhrushev and others.
 * https://github.com/mfvanek/pg-index-health-demo
 *
 * Licensed under the Apache License 2.0
 */

package io.github.mfvanek.pg.index.health.demo.kotlin

import io.github.mfvanek.pg.core.checks.common.DatabaseCheckOnHost
import io.github.mfvanek.pg.core.checks.common.Diagnostic
import io.github.mfvanek.pg.index.health.demo.kotlin.utils.BasePgIndexHealthDemoSpringBootTest
import io.github.mfvanek.pg.model.column.Column
import io.github.mfvanek.pg.model.column.ColumnWithSerialType
import io.github.mfvanek.pg.model.column.PgColumnType
import io.github.mfvanek.pg.model.constraint.Constraint
import io.github.mfvanek.pg.model.constraint.ConstraintType
import io.github.mfvanek.pg.model.constraint.DuplicatedForeignKeys
import io.github.mfvanek.pg.model.constraint.ForeignKey
import io.github.mfvanek.pg.model.context.PgContext
import io.github.mfvanek.pg.model.dbobject.AnyObject
import io.github.mfvanek.pg.model.dbobject.DbObject
import io.github.mfvanek.pg.model.dbobject.PgObjectType
import io.github.mfvanek.pg.model.index.DuplicatedIndexes
import io.github.mfvanek.pg.model.index.Index
import io.github.mfvanek.pg.model.index.IndexWithColumns
import io.github.mfvanek.pg.model.predicates.SkipLiquibaseTablesPredicate
import io.github.mfvanek.pg.model.sequence.SequenceState
import io.github.mfvanek.pg.model.table.Table
import io.github.mfvanek.pg.model.table.TableWithColumns
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired

private const val CUSTOM_CHECKS_COUNT = 2
private const val BUYER_TABLE = "buyer"
private const val ORDER_ITEM_TABLE = "order_item"
private const val ORDERS_TABLE = "orders"
private const val ORDER_ID_COLUMN = "order_id"
private const val ID_COLUMN = "id"
private const val SKU_COLUMN = "sku"
private const val PHONE_COLUMN = "phone"
private const val FIRST_NAME_COLUMN = "first_name"
private const val DICTIONARY_TABLE = "\"dictionary-to-delete\""
private const val COURIER_TABLE = "courier"
private const val REPORTS_TABLE = "reports"

internal class DatabaseStructureStaticAnalysisTest : BasePgIndexHealthDemoSpringBootTest() {
    @Autowired
    private lateinit var ctx: PgContext

    @Autowired
    private lateinit var checks: List<DatabaseCheckOnHost<out DbObject>>

    @Test
    @DisplayName("Always check PostgreSQL version in your tests")
    fun checkPostgresVersion() {
        val pgVersion: String? = jdbcTemplate.queryForObject("select version();", String::class.java)
        assertThat(pgVersion)
            .startsWith("PostgreSQL 19.0")
    }

    @Test
    fun databaseStructureCheckForPublicSchema() {
        assertThat(checks)
            .hasSize(Diagnostic.entries.size + CUSTOM_CHECKS_COUNT)

        checks.forEach { check ->
            assertThat(check.check(SkipLiquibaseTablesPredicate.ofDefault()))
                .`as`(check.name)
                .isEmpty()
        }
    }

    @Test
    @Suppress("LongMethod", "CyclomaticComplexMethod")
    fun databaseStructureCheckForDemoSchema() {
        assertThat(checks)
            .hasSize(Diagnostic.entries.size + CUSTOM_CHECKS_COUNT)

        // Skip all runtime checks except SEQUENCE_OVERFLOW
        checks.filter { check -> check.name == Diagnostic.SEQUENCE_OVERFLOW.getName() || check.isStatic }
            .forEach { check ->
                val checksAssert = assertThat(check.check(ctx))
                    .`as`(check.name)
                    .usingRecursiveFieldByFieldElementComparator()

                when (check.name) {
                    "INVALID_INDEXES" ->
                        checksAssert
                            .hasSize(1)
                            // HOW TO FIX: drop index concurrently, fix data in the table, then create index concurrently again
                            .containsExactly(
                                Index.of(ctx, BUYER_TABLE, "i_buyer_email")
                            )

                    "DUPLICATED_INDEXES" ->
                        checksAssert
                            .hasSize(2)
                            // HOW TO FIX: do not manually create index for column with unique constraint
                            .containsExactly(
                                DuplicatedIndexes.of(
                                    IndexWithColumns.of(
                                        ctx,
                                        BUYER_TABLE,
                                        "idx_buyer_pk",
                                        16_384L,
                                        Column.ofBigint(ctx, BUYER_TABLE, ID_COLUMN)
                                    ),
                                    IndexWithColumns.of(
                                        ctx,
                                        BUYER_TABLE,
                                        "buyer_pkey",
                                        16_384L,
                                        Column.ofBigint(ctx, BUYER_TABLE, ID_COLUMN)
                                    )
                                ),
                                DuplicatedIndexes.of(
                                    IndexWithColumns.of(
                                        ctx,
                                        ORDER_ITEM_TABLE,
                                        "i_order_item_sku_order_id_unique",
                                        8_192L,
                                        Column.ofVarchar(ctx, ORDER_ITEM_TABLE, SKU_COLUMN),
                                        Column.ofBigint(ctx, ORDER_ITEM_TABLE, ORDER_ID_COLUMN)
                                    ),
                                    IndexWithColumns.of(
                                        ctx,
                                        ORDER_ITEM_TABLE,
                                        "order_item_sku_order_id_key",
                                        8_192L,
                                        Column.ofVarchar(ctx, ORDER_ITEM_TABLE, SKU_COLUMN),
                                        Column.ofBigint(ctx, ORDER_ITEM_TABLE, ORDER_ID_COLUMN)
                                    )
                                )
                            )

                    "INTERSECTED_INDEXES" ->
                        checksAssert
                            .hasSize(3)
                            // HOW TO FIX: consider using an index with a different column order or just delete unnecessary indexes
                            .containsExactly(
                                DuplicatedIndexes.of(
                                    IndexWithColumns.of(
                                        ctx,
                                        BUYER_TABLE,
                                        "i_buyer_first_name",
                                        16_384L,
                                        Column.ofVarchar(ctx, BUYER_TABLE, FIRST_NAME_COLUMN)
                                    ),
                                    IndexWithColumns.of(
                                        ctx,
                                        BUYER_TABLE,
                                        "i_buyer_names",
                                        16_384L,
                                        Column.ofVarchar(ctx, BUYER_TABLE, FIRST_NAME_COLUMN),
                                        Column.ofVarchar(ctx, BUYER_TABLE, "last_name"),
                                        Column.ofNullableVarchar(ctx, BUYER_TABLE, "middle_name")
                                    )
                                ),
                                DuplicatedIndexes.of(
                                    IndexWithColumns.of(
                                        ctx,
                                        BUYER_TABLE,
                                        "i_buyer_id_phone",
                                        16_384L,
                                        Column.ofBigint(ctx, BUYER_TABLE, ID_COLUMN),
                                        Column.ofVarchar(ctx, BUYER_TABLE, PHONE_COLUMN)
                                    ),
                                    IndexWithColumns.of(
                                        ctx,
                                        BUYER_TABLE,
                                        "buyer_pkey",
                                        16_384L,
                                        Column.ofBigint(ctx, BUYER_TABLE, ID_COLUMN)
                                    )
                                ),
                                DuplicatedIndexes.of(
                                    IndexWithColumns.of(
                                        ctx,
                                        BUYER_TABLE,
                                        "i_buyer_id_phone",
                                        16_384L,
                                        Column.ofBigint(ctx, BUYER_TABLE, ID_COLUMN),
                                        Column.ofVarchar(ctx, BUYER_TABLE, PHONE_COLUMN)
                                    ),
                                    IndexWithColumns.of(
                                        ctx,
                                        BUYER_TABLE,
                                        "idx_buyer_pk",
                                        16_384L,
                                        Column.ofBigint(ctx, BUYER_TABLE, ID_COLUMN)
                                    )
                                )
                            )

                    "FOREIGN_KEYS_WITHOUT_INDEX" ->
                        checksAssert
                            .hasSize(5)
                            // HOW TO FIX: create indexes on columns under foreign key constraint
                            .containsExactly(
                                ForeignKey.ofBigint(
                                    ctx,
                                    ORDER_ITEM_TABLE,
                                    "order_item_order_id_fk_duplicate",
                                    ORDER_ID_COLUMN
                                ),
                                ForeignKey.ofBigint(
                                    ctx,
                                    ORDER_ITEM_TABLE,
                                    "order_item_order_id_fkey",
                                    ORDER_ID_COLUMN
                                ),
                                ForeignKey.ofInteger(
                                    ctx,
                                    ORDER_ITEM_TABLE,
                                    "order_item_warehouse_id_fk",
                                    "warehouse_id"
                                ),
                                ForeignKey.ofBigint(ctx, ORDERS_TABLE, "orders_buyer_id_fkey", "buyer_id"),
                                ForeignKey.ofNullableBigint(ctx, "payment", "payment_order_id_fkey", ORDER_ID_COLUMN)
                            )

                    "TABLES_WITHOUT_PRIMARY_KEY" ->
                        checksAssert
                            .hasSize(2)
                            // HOW TO FIX: add a primary key to the table
                            .containsExactly(
                                Table.of(ctx, DICTIONARY_TABLE),
                                Table.of(ctx, "payment", 4_276_224L)
                            )

                    "INDEXES_WITH_NULL_VALUES" ->
                        checksAssert
                            .hasSize(1)
                            // HOW TO FIX: consider excluding null values from the index if it's possible
                            .containsExactly(
                                IndexWithColumns.of(
                                    Index.of(ctx, BUYER_TABLE, "i_buyer_middle_name", 16_384L),
                                    Column.ofNullableVarchar(ctx, BUYER_TABLE, "middle_name")
                                )
                            )

                    "INDEXES_WITH_BOOLEAN" ->
                        checksAssert
                            .hasSize(1)
                            .containsExactly(
                                IndexWithColumns.of(
                                    ctx,
                                    ORDERS_TABLE,
                                    "i_orders_preorder",
                                    8_192L,
                                    Column.ofBoolean(ctx, ORDERS_TABLE, "preorder")
                                )
                            )

                    "NOT_VALID_CONSTRAINTS" ->
                        checksAssert
                            .hasSize(1)
                            .containsExactly(
                                Constraint.ofType(
                                    ctx,
                                    ORDER_ITEM_TABLE,
                                    "order_item_amount_less_than_100",
                                    ConstraintType.CHECK
                                )
                            )

                    "BTREE_INDEXES_ON_ARRAY_COLUMNS" ->
                        checksAssert
                            .hasSize(1)
                            .containsExactly(
                                IndexWithColumns.of(
                                    ctx,
                                    ORDER_ITEM_TABLE,
                                    "order_item_categories_idx",
                                    8_192L,
                                    Column.ofNullable(ctx, ORDER_ITEM_TABLE, "categories", PgColumnType.TEXT.arrayType)
                                )
                            )

                    "SEQUENCE_OVERFLOW" ->
                        checksAssert
                            .hasSize(1)
                            .containsExactly(
                                SequenceState.of(ctx, "payment_num_seq", "smallint", 8.44)
                            )

                    "PRIMARY_KEYS_WITH_SERIAL_TYPES" ->
                        checksAssert
                            .hasSize(1)
                            .containsExactly(
                                ColumnWithSerialType.ofBigSerial(
                                    ctx,
                                    COURIER_TABLE,
                                    "id",
                                    "courier_id_seq"
                                )
                            )

                    "DUPLICATED_FOREIGN_KEYS" ->
                        checksAssert
                            .hasSize(1)
                            .containsExactly(
                                DuplicatedForeignKeys.of(
                                    ForeignKey.ofBigint(
                                        ctx,
                                        ORDER_ITEM_TABLE,
                                        "order_item_order_id_fk_duplicate",
                                        ORDER_ID_COLUMN
                                    ),
                                    ForeignKey.ofBigint(
                                        ctx,
                                        ORDER_ITEM_TABLE,
                                        "order_item_order_id_fkey",
                                        ORDER_ID_COLUMN
                                    )
                                )
                            )

                    "POSSIBLE_OBJECT_NAME_OVERFLOW" ->
                        checksAssert
                            .hasSize(1)
                            .containsExactly(
                                AnyObject.ofType(
                                    ctx,
                                    "idx_courier_phone_and_email_should_be_unique_very_long_name_tha",
                                    PgObjectType.INDEX
                                )
                            )

                    "FOREIGN_KEYS_WITH_UNMATCHED_COLUMN_TYPE" ->
                        checksAssert
                            .hasSize(1)
                            .containsExactly(
                                ForeignKey.ofInteger(
                                    ctx,
                                    ORDER_ITEM_TABLE,
                                    "order_item_warehouse_id_fk",
                                    "warehouse_id"
                                )
                            )

                    "TABLES_NOT_LINKED_TO_OTHERS" ->
                        checksAssert
                            .hasSize(2)
                            .containsExactly(
                                Table.of(ctx, DICTIONARY_TABLE),
                                Table.of(ctx, REPORTS_TABLE)
                            )

                    "TABLES_WITH_ZERO_OR_ONE_COLUMN" ->
                        checksAssert
                            .hasSize(1)
                            .containsExactly(
                                TableWithColumns.ofBigint(ctx, DICTIONARY_TABLE, "\"dict-id\"")
                            )

                    "OBJECTS_NOT_FOLLOWING_NAMING_CONVENTION" ->
                        checksAssert
                            .hasSize(3)
                            .containsExactly(
                                AnyObject.ofType(
                                    ctx,
                                    "\"dictionary-to-delete_dict-id_not_null\"",
                                    PgObjectType.CONSTRAINT
                                ),
                                AnyObject.ofType(ctx, "\"dictionary-to-delete_dict-id_seq\"", PgObjectType.SEQUENCE),
                                AnyObject.ofType(ctx, DICTIONARY_TABLE, PgObjectType.TABLE)
                            )

                    "COLUMNS_WITHOUT_DESCRIPTION", "COLUMNS_NOT_FOLLOWING_NAMING_CONVENTION" ->
                        checksAssert
                            .hasSize(1)
                            .containsExactly(
                                Column.ofBigint(ctx, DICTIONARY_TABLE, "\"dict-id\"")
                            )

                    "COLUMNS_WITH_FIXED_LENGTH_VARCHAR" ->
                        checksAssert
                            .hasSize(12)
                            .containsExactly(
                                Column.ofVarchar(ctx, BUYER_TABLE, "email"),
                                Column.ofVarchar(ctx, BUYER_TABLE, FIRST_NAME_COLUMN),
                                Column.ofNullableVarchar(ctx, BUYER_TABLE, "ip_address"),
                                Column.ofVarchar(ctx, BUYER_TABLE, "last_name"),
                                Column.ofNullableVarchar(ctx, BUYER_TABLE, "middle_name"),
                                Column.ofVarchar(ctx, BUYER_TABLE, PHONE_COLUMN),
                                Column.ofVarchar(ctx, COURIER_TABLE, "email"),
                                Column.ofVarchar(ctx, COURIER_TABLE, FIRST_NAME_COLUMN),
                                Column.ofVarchar(ctx, COURIER_TABLE, "last_name"),
                                Column.ofVarchar(ctx, COURIER_TABLE, PHONE_COLUMN),
                                Column.ofVarchar(ctx, ORDER_ITEM_TABLE, SKU_COLUMN),
                                Column.ofVarchar(ctx, "warehouse", "name")
                            )

                    "ALL_PRIMARY_KEYS_MUST_BE_NAMED_AS_ID" ->
                        checksAssert
                            .hasSize(1)
                            .containsExactly(
                                TableWithColumns.of(
                                    Table.of(ctx, REPORTS_TABLE),
                                    Column.ofDate(ctx, REPORTS_TABLE, "report_date"),
                                    Column.ofBigint(ctx, REPORTS_TABLE, "shop_id")
                                )
                            )

                    else -> checksAssert.isEmpty()
                }
            }
    }
}
