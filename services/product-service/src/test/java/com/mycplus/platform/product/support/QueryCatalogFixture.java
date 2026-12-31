package com.mycplus.platform.product.support;

import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Twelve active products, each in a different child category of one root.
 *
 * <p>The fixture is used by the query-count tests and the N+1 failure demo. Names ascend from
 * 01 to 12; prices descend from 120.00 to 10.00, so price order is the reverse of name order.
 */
public final class QueryCatalogFixture {

    public static final UUID ROOT_ID = UUID.fromString("22222222-2222-2222-2222-000000000000");
    public static final int PRODUCT_COUNT = 12;

    private static final String FIXED_TIME = "2026-01-15 09:30:00.123456";
    private static final String[] SEEDED_CATEGORIES = {
        "00000000-0000-0000-0000-000000000001",
        "00000000-0000-0000-0000-000000000002",
        "00000000-0000-0000-0000-000000000003",
        "00000000-0000-0000-0000-000000000004",
        "00000000-0000-0000-0000-000000000005",
        "00000000-0000-0000-0000-000000000006"
    };

    private QueryCatalogFixture() {
    }

    public static UUID categoryId(int index) {
        return UUID.fromString(String.format("22222222-2222-2222-2222-%012d", index));
    }

    public static UUID productId(int index) {
        return UUID.fromString(String.format("33333333-3333-3333-3333-%012d", index));
    }

    public static String productName(int index) {
        return String.format("Query Product %02d", index);
    }

    public static void insert(JdbcTemplate jdbc) {
        jdbc.update(
                "INSERT INTO category (id, name, parent_id) VALUES (?, ?, NULL)",
                ROOT_ID.toString(),
                "Query Root");
        for (int index = 1; index <= PRODUCT_COUNT; index++) {
            UUID categoryId = categoryId(index);
            jdbc.update(
                    "INSERT INTO category (id, name, parent_id) VALUES (?, ?, ?)",
                    categoryId.toString(),
                    String.format("Query Category %02d", index),
                    ROOT_ID.toString());
            jdbc.update(
                    "INSERT INTO product (id, sku, name, price, currency, category_id, status, "
                            + "version, created_at, updated_at) VALUES (?, ?, ?, ?, 'USD', ?, 'ACTIVE', 0, ?, ?)",
                    productId(index).toString(),
                    String.format("QRY-%03d", index),
                    productName(index),
                    new BigDecimal((13 - index) * 10).setScale(2),
                    categoryId.toString(),
                    FIXED_TIME,
                    FIXED_TIME);
        }
    }

    public static void clean(JdbcTemplate jdbc) {
        jdbc.update("DELETE FROM product");
        String placeholders = String.join(", ", java.util.Collections.nCopies(
                SEEDED_CATEGORIES.length, "?"));
        Object[] args = java.util.Arrays.stream(SEEDED_CATEGORIES)
                .map(UUID::fromString)
                .map(UUID::toString)
                .toArray();
        jdbc.update(
                "DELETE FROM category WHERE parent_id IS NOT NULL AND id NOT IN (" + placeholders + ")",
                args);
        jdbc.update(
                "DELETE FROM category WHERE parent_id IS NULL AND id NOT IN (" + placeholders + ")",
                args);
    }
}
