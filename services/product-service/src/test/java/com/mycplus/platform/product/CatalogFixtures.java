package com.mycplus.platform.product;

import com.mycplus.platform.product.domain.Category;
import com.mycplus.platform.product.domain.Money;
import com.mycplus.platform.product.domain.Product;
import com.mycplus.platform.product.domain.Sku;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Shared test catalog. Ids are fixed so traversal and ordering assertions are readable.
 */
public final class CatalogFixtures {

    public static final UUID DESKS = UUID.fromString("00000000-0000-0000-0000-000000000001");
    public static final UUID SEATING = UUID.fromString("00000000-0000-0000-0000-000000000002");
    public static final UUID CORNER_DESKS = UUID.fromString("00000000-0000-0000-0000-000000000003");
    public static final UUID STANDING_DESKS = UUID.fromString("00000000-0000-0000-0000-000000000004");
    public static final UUID ELECTRIC_STANDING_DESKS =
            UUID.fromString("00000000-0000-0000-0000-000000000005");
    public static final UUID CHAIRS = UUID.fromString("00000000-0000-0000-0000-000000000006");
    public static final Instant FIXED_TIME = Instant.parse("2026-01-15T09:30:00Z");

    private CatalogFixtures() {
    }

    /**
     * A small forest in scrambled input order:
     *
     * <pre>
     * Desks
     *   Corner Desks
     *   Standing Desks
     *     Electric Standing Desks
     * Seating
     *   Chairs
     * </pre>
     */
    public static List<Category> categories() {
        return List.of(
                new Category(CHAIRS, "Chairs", SEATING),
                new Category(DESKS, "Desks", null),
                new Category(ELECTRIC_STANDING_DESKS, "Electric Standing Desks", STANDING_DESKS),
                new Category(SEATING, "Seating", null),
                new Category(CORNER_DESKS, "Corner Desks", DESKS),
                new Category(STANDING_DESKS, "Standing Desks", DESKS));
    }

    public static Product draft(String sku, String name, String price, UUID categoryId) {
        return Product.create(new Sku(sku), name, Money.usd(price), categoryId, FIXED_TIME);
    }

    public static Product active(String sku, String name, String price, UUID categoryId) {
        return draft(sku, name, price, categoryId).publish(FIXED_TIME);
    }

    public static Product archived(String sku, String name, String price, UUID categoryId) {
        return draft(sku, name, price, categoryId).publish(FIXED_TIME).archive(FIXED_TIME);
    }

    /**
     * Active products with unique prices, used for the top-k demonstration.
     */
    public static List<Product> topKProducts(int count) {
        List<Product> products = new ArrayList<>(count);
        for (int index = 1; index <= count; index++) {
            products.add(active(
                    String.format(Locale.ROOT, "SKU-%05d", index),
                    String.format(Locale.ROOT, "Product %05d", index),
                    String.format(Locale.ROOT, "%d.00", index),
                    DESKS));
        }
        return products;
    }
}
